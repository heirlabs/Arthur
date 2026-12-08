// spec/app/platform/index.md, "Story: See my saved change on the page I have open"
import { spawn, spawnSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { expect, test } from "vitest";

const fixture = path.join(import.meta.dirname, "fixtures/dev-left-running");
const vitest = path.join(path.dirname(fileURLToPath(import.meta.resolve("vitest/package.json"))), "vitest.mjs");
/** Long enough for a cold `pnpm dev` and Vitest's own worker teardown; a run kept alive by a dev server never ends. */
const ends = 150_000;

async function serving(origin: string): Promise<boolean> {
  return fetch(origin, { signal: AbortSignal.timeout(5_000) }).then(() => true, () => false);
}

/** Every process group listening on the origin's port, so a server the run left behind is stopped after the check. */
function stopListeners(origin: string) {
  const port = new URL(origin).port;
  const listening = spawnSync("lsof", ["-t", `-iTCP:${port}`, "-sTCP:LISTEN"], { encoding: "utf8" });
  if (listening.error) throw listening.error;
  for (const pid of listening.stdout.split("\n").filter(Boolean)) {
    const group = spawnSync("ps", ["-o", "pgid=", "-p", pid], { encoding: "utf8" }).stdout.trim();
    if (group) process.kill(-Number(group), "SIGTERM");
  }
}

test("A journey that fails after starting pnpm dev still lets the test run end, and leaves no dev server serving", async () => {
  const scratch = fs.mkdtempSync(path.join(os.tmpdir(), "dev-left-running-"));
  const originFile = path.join(scratch, "origin");
  const env = Object.fromEntries(Object.entries(process.env).filter(([key]) => !key.startsWith("VITEST") && key !== "SPEC_TESTS"));
  const run = spawn(process.execPath, [vitest, "run", "--config", path.join(fixture, "vitest.config.ts")], {
    cwd: fixture,
    env: { ...env, DEV_LEFT_RUNNING_ORIGIN: originFile },
    stdio: ["ignore", "pipe", "pipe"],
    detached: true,
  });
  let said = "";
  run.stdout.on("data", (chunk: Buffer) => { said += chunk; });
  run.stderr.on("data", (chunk: Buffer) => { said += chunk; });
  const exited = new Promise<{ code: number | null }>((done) => run.once("exit", (code) => done({ code })));
  try {
    const ended = await Promise.race([exited, new Promise<"still running">((done) => setTimeout(done, ends, "still running"))]);
    expect(ended, said).toEqual({ code: 1 });
    expect(said).toContain("the browser did not start");
    const origin = fs.readFileSync(originFile, "utf8");
    // SIGTERM reaches the server as the run ends; give it a moment to close its port.
    await expect.poll(() => serving(origin), { timeout: 15_000, interval: 500 }).toBe(false);
  } finally {
    if (run.exitCode === null && run.signalCode === null) process.kill(-run.pid!, "SIGKILL");
    if (fs.existsSync(originFile)) stopListeners(fs.readFileSync(originFile, "utf8"));
    fs.rmSync(scratch, { recursive: true, force: true });
  }
}, ends + 60_000);
