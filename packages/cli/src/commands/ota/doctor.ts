import fs from "node:fs";
import path from "node:path";
import { stableOsManifest } from "../pixel-stable.ts";

export type DoctorStatus = "pass" | "warn" | "fail";

export interface DoctorCheck {
  readonly id: string;
  readonly status: DoctorStatus;
  readonly summary: string;
  readonly detail?: string;
}

export interface DoctorReport {
  readonly ok: boolean;
  readonly passed: number;
  readonly warnings: number;
  readonly failed: number;
  readonly checks: readonly DoctorCheck[];
}

function readText(filePath: string): string | undefined {
  if (!fs.existsSync(filePath)) return undefined;
  return fs.readFileSync(filePath, "utf8");
}

function readJson(filePath: string): Record<string, unknown> | undefined {
  const raw = readText(filePath);
  if (raw === undefined) return undefined;
  const parsed: unknown = JSON.parse(raw);
  if (typeof parsed !== "object" || parsed === null || Array.isArray(parsed)) return undefined;
  return parsed as Record<string, unknown>;
}

function matchStringVal(text: string, name: string): string | undefined {
  return new RegExp(`pure val ${name}\\s*=\\s*"([^"]+)"`).exec(text)?.[1];
}

function matchIntVal(text: string, name: string): number | undefined {
  const raw = new RegExp(`pure val ${name}\\s*=\\s*(\\d+)`).exec(text)?.[1];
  return raw === undefined ? undefined : Number(raw);
}

/** Repositories named inside a Quint `Set(...)` other than heirlabs/arthur. An empty set is the only trusted shape. */
function foreignRepositories(text: string, name: string): string[] {
  const raw = new RegExp(`pure val ${name}\\s*=\\s*Set\\(([^)]*)\\)`).exec(text)?.[1] ?? "";
  const names = [...raw.matchAll(/"([^"]+)"/g)].map((match) => match[1] ?? "").filter((repo) => repo !== "heirlabs/arthur");
  return names.length === 0 ? [] : [`spec ${name} trusts ${names.join(", ")}`];
}

/** Repo slugs inside ALLOWED_REPOSITORIES other than heirlabs/arthur. */
function foreignAllowList(producer: string): string[] {
  const block = /ALLOWED_REPOSITORIES = frozenset\(\{([\s\S]*?)\}\)/.exec(producer)?.[1] ?? "";
  const names = [...block.matchAll(/"([^"]+)"/g)].map((match) => match[1] ?? "").filter((repo) => repo !== "heirlabs/arthur");
  return names.length === 0 ? [] : [`producer trusts ${names.join(", ")}`];
}

function checkLauncherChannel(rootDir: string): DoctorCheck {
  const spec = readText(path.join(rootDir, "spec/release/index.md")) ?? "";
  const cap = readText(path.join(rootDir, "apps/app/capacitor.config.ts")) ?? "";
  const host = readJson(path.join(rootDir, "apps/app/android/host.json"));
  const repo = matchStringVal(spec, "channelRepository");
  const repoId = matchIntVal(spec, "channelRepositoryId");
  const tag = matchStringVal(spec, "channelTag");
  const manifest = matchStringVal(spec, "channelManifest");
  const expectedUrl = repo && tag && manifest
    ? `https://github.com/${repo}/releases/download/${tag}/${manifest}`
    : undefined;
  const capUrl = /updateManifestUrl\s*=\s*"([^"]+)"/.exec(cap)?.[1];
  const fields = Array.isArray(host?.buildConfigFields) ? host.buildConfigFields : [];
  const hostField = fields.find(
    (entry): entry is Record<string, unknown> =>
      typeof entry === "object" && entry !== null && (entry as Record<string, unknown>).name === "HEIR_UPDATE_MANIFEST_URL",
  );
  const hostUrl = typeof hostField?.value === "string" ? hostField.value : undefined;
  const issues: string[] = [];
  if (repo !== "heirlabs/arthur") issues.push(`spec channelRepository is ${String(repo)}, expected heirlabs/arthur`);
  if (repoId !== 1487590633) issues.push(`spec channelRepositoryId is ${String(repoId)}, expected 1487590633`);
  issues.push(...foreignRepositories(spec, "earlierRepositories"));
  if (/alpha(?:compute|phone)/i.test(spec)) issues.push("spec release channel still names the upstream brand");
  if (expectedUrl === undefined || capUrl !== expectedUrl) issues.push(`capacitor.config.ts updateManifestUrl (${String(capUrl)}) differs from spec (${String(expectedUrl)})`);
  if (expectedUrl === undefined || hostUrl !== expectedUrl) issues.push(`android/host.json HEIR_UPDATE_MANIFEST_URL (${String(hostUrl)}) differs from spec (${String(expectedUrl)})`);
  if (issues.length > 0) {
    return { id: "launcher-channel-url", status: "fail", summary: "Launcher channel URLs or aliases disagree", detail: issues.join("; ") };
  }
  return { id: "launcher-channel-url", status: "pass", summary: `Launcher channel aligned on ${expectedUrl}` };
}

function checkOsChannel(rootDir: string): DoctorCheck {
  const osSpec = readText(path.join(rootDir, "spec/release/os.md")) ?? "";
  const enrollment = readJson(path.join(rootDir, "apps/app/aosp/pilot-system-update-enrollment.json"));
  const specManifest = /manifest:\s*"([^"]+)"/.exec(osSpec)?.[1];
  const specCert = /certificate:\s*"([0-9a-f]{64})"/.exec(osSpec)?.[1];
  const enrollManifest = typeof enrollment?.manifestUrl === "string" ? enrollment.manifestUrl : undefined;
  const enrollCert = typeof enrollment?.otaCertificateSha256 === "string" ? enrollment.otaCertificateSha256 : undefined;
  const expected = "https://github.com/heirlabs/arthur/releases/download/os-pilot/heir-os-update.json";
  const issues: string[] = [];
  issues.push(...foreignRepositories(osSpec, "osEarlierRepositories"));
  if (specManifest !== stableOsManifest) issues.push(`spec/release/os.md pinned manifest is ${String(specManifest)}`);
  if (enrollManifest !== expected) issues.push(`pilot-system-update-enrollment.json manifestUrl is ${String(enrollManifest)}`);
  if (!specCert || specCert !== enrollCert) issues.push("OS OTA certificate digest disagrees between spec/release/os.md and pilot-system-update-enrollment.json");
  if (issues.length > 0) {
    return { id: "os-channel-url", status: "fail", summary: "AOSP OS channel enrollment disagrees with spec", detail: issues.join("; ") };
  }
  return { id: "os-channel-url", status: "pass", summary: `Production OS enrollment uses ${stableOsManifest}, and the existing pilot uses ${expected}` };
}

function checkProducerScript(rootDir: string): DoctorCheck {
  const producer = readText(path.join(rootDir, "scripts/ci/app_update_producer.py")) ?? "";
  const issues: string[] = [];
  if (!producer.includes("REPOSITORY_ID = 1487590633")) issues.push("missing REPOSITORY_ID = 1487590633");
  if (!producer.includes('"heirlabs/arthur"')) issues.push("does not admit heirlabs/arthur");
  if (/alpha(?:compute|phone)/i.test(producer)) issues.push("producer still names the upstream brand");
  issues.push(...foreignAllowList(producer));
  const embedding = readText(path.join(rootDir, "scripts/ci/embedding-artifacts.py")) ?? "";
  const embeddingRepo = /REPOSITORY = ['"]([^'"]+)['"]/.exec(embedding)?.[1];
  if (embeddingRepo !== "heirlabs/arthur") issues.push(`embedding-artifacts.py REPOSITORY is ${String(embeddingRepo)}, expected heirlabs/arthur`);
  if (producer.includes('["full_name"].lower() == REPOSITORY')) issues.push("still compares full_name strictly against single REPOSITORY string");
  if (issues.length > 0) {
    return { id: "producer-repo-id", status: "fail", summary: "app_update_producer.py repository check needs update", detail: issues.join("; ") };
  }
  return { id: "producer-repo-id", status: "pass", summary: "app_update_producer.py binds repo ID 1487590633 and trusts only heirlabs/arthur" };
}

function checkReleaseSigner(rootDir: string): DoctorCheck {
  const signer = readJson(path.join(rootDir, "apps/app/aosp/signing/release-signer.json"));
  const custody = readJson(path.join(rootDir, "apps/app/aosp/signing/os-custody-expected.json"));
  const issues: string[] = [];
  if (!signer || !custody) {
    return { id: "release-signer-record", status: "fail", summary: "Release signer or custody record is missing" };
  }
  if ("apkSigningRotation" in signer) issues.push("retired apkSigningRotation field present in release-signer.json");
  if (signer.signerSha256 !== custody.appSignerSha256) issues.push("release-signer.json signerSha256 differs from os-custody-expected.json appSignerSha256");
  if (issues.length > 0) {
    return { id: "release-signer-record", status: "fail", summary: "Release signer record check failed", detail: issues.join("; ") };
  }
  return { id: "release-signer-record", status: "pass", summary: "Single enrolled app signer matches custody record with no key rotation" };
}

function inertWorkflow(name: string, text: string | undefined): DoctorCheck {
  const issues: string[] = [];
  if (text === undefined) issues.push("workflow file missing");
  else {
    if (!/^on:\n {2}workflow_dispatch:\n/m.test(text)) issues.push("must run only on workflow_dispatch");
    if (!text.includes("inert:")) issues.push("missing inert marker");
    if (/alpha(?:compute|phone)/i.test(text) || text.includes("projects/484320254111")) issues.push("still points at the upstream brand or project");
  }
  return issues.length > 0
    ? { id: name, status: "fail", summary: `${name} is not an inert HEIR workflow`, detail: issues.join("; ") }
    : { id: name, status: "pass", summary: `${name} is inert until HEIR has its own release infrastructure` };
}

function checkReleaseWorkflows(rootDir: string): readonly DoctorCheck[] {
  return [
    inertWorkflow("release-workflow", readText(path.join(rootDir, ".github/workflows/release.yml"))),
    inertWorkflow("os-publish-workflow", readText(path.join(rootDir, ".github/workflows/release-os-ota-publish.yml"))),
  ];
}

function checkUpstreamInstallSelfUpdates(rootDir: string): DoctorCheck {
  const lock = readJson(path.join(rootDir, "eliza.lock.json"));
  const commit = typeof lock?.commit === "string" ? lock.commit.slice(0, 12) : "unknown";
  const staging = readText(path.join(rootDir, ".eliza/spec/os/image/staging.md"));
  const overlay = readText(path.join(rootDir, ".eliza/packages/os/aosp/stage-launcher-overlay.ts"));
  if (staging === undefined || overlay === undefined) {
    return { id: "upstream-install-self-updates", status: "warn", summary: `.eliza checkout absent (pin ${commit}); run pnpm eliza to verify INSTALL_SELF_UPDATES` };
  }
  const admittedInSpec = staging.includes("android.permission.INSTALL_SELF_UPDATES");
  const admittedInOverlay = overlay.includes("android.permission.INSTALL_SELF_UPDATES");
  if (!admittedInSpec || !admittedInOverlay) {
    return {
      id: "upstream-install-self-updates",
      status: "warn",
      summary: `Pinned .eliza (${commit}) does not yet admit INSTALL_SELF_UPDATES in AOSP staging`,
      detail: `staging.md=${String(admittedInSpec)}, stage-launcher-overlay.ts=${String(admittedInOverlay)}; merge upstream PR and advance eliza.lock.json`,
    };
  }
  return { id: "upstream-install-self-updates", status: "pass", summary: `Pinned .eliza (${commit}) admits INSTALL_SELF_UPDATES in AOSP staging` };
}

function checkOsRecoveryDrills(rootDir: string): DoctorCheck {
  const channel = readJson(path.join(rootDir, "apps/app/aosp/pixel10a-ota-channel.json"));
  if (!channel) {
    return { id: "os-recovery-drills", status: "fail", summary: "apps/app/aosp/pixel10a-ota-channel.json is missing" };
  }
  const drills = typeof channel.drills === "object" && channel.drills !== null ? (channel.drills as Record<string, unknown>) : {};
  const pending = Object.entries(drills).filter(([, state]) => state !== "passed").map(([name, state]) => `${name}=${String(state)}`);
  if (pending.length > 0) {
    return {
      id: "os-recovery-drills",
      status: "warn",
      summary: "Pixel 10a OS recovery drills not yet complete (updater remains safely disabled)",
      detail: pending.join(", "),
    };
  }
  return { id: "os-recovery-drills", status: "pass", summary: "All four Pixel 10a physical recovery drills passed" };
}

/** Audits monorepo OTA configuration, release workflows, signer alignment, and upstream AOSP staging readiness. */
export function runOtaDoctor(rootDir: string): DoctorReport {
  const checks: readonly DoctorCheck[] = [
    checkLauncherChannel(rootDir),
    checkOsChannel(rootDir),
    checkProducerScript(rootDir),
    checkReleaseSigner(rootDir),
    ...checkReleaseWorkflows(rootDir),
    checkUpstreamInstallSelfUpdates(rootDir),
    checkOsRecoveryDrills(rootDir),
  ];
  const passed = checks.filter((check) => check.status === "pass").length;
  const warnings = checks.filter((check) => check.status === "warn").length;
  const failed = checks.filter((check) => check.status === "fail").length;
  return { ok: failed === 0, passed, warnings, failed, checks };
}
