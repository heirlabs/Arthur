import { execFileSync } from "node:child_process";
import { readdirSync, readFileSync, statSync } from "node:fs";
import path from "node:path";

const root = path.resolve(import.meta.dirname, "../..");

const allowed = [
  /^LICENSE$/,
  /^vibestack\/LICENSE$/,
  /^vibestack\/studio\/LICENSE$/,
  /^spec\/lock\.json$/,
  /^pnpm-lock\.yaml$/,
  /^eliza\.lock\.json$/,
  /^scripts\/ci\/heir-brand-lint\.mjs$/,
  /^apps\/app\/licenses\//,
  /^apps\/app\/public\/licenses\//,
];

const patterns = [
  { name: "alphacompute", re: /alphacompute/i },
  { name: "alphaphone", re: /alphaphone/i },
  { name: "Alpha Compute", re: /alpha\s+compute/i },
  { name: "ai.alphacompute", re: /ai\.alphacompute/i },
];

const skipDir = new Set([".git", "node_modules", "gen", "dist", ".spec-cache", ".studio", ".eliza"]);

function walk(dir, out) {
  for (const name of readdirSync(dir)) {
    if (skipDir.has(name)) continue;
    const full = path.join(dir, name);
    const rel = path.relative(root, full);
    if (statSync(full).isDirectory()) walk(full, out);
    else out.push(rel);
  }
}

const files = [];
walk(root, files);
const hits = [];
const isAllowed = (rel) => allowed.some((rule) => rule.test(rel));

for (const rel of files) {
  if (isAllowed(rel)) continue;
  let text;
  try {
    text = readFileSync(path.join(root, rel), "utf8");
  } catch {
    continue;
  }
  if (text.includes("\0")) continue;
  for (const pattern of patterns) {
    if (pattern.re.test(text)) hits.push(`${rel}: ${pattern.name}`);
  }
}

let tracked = [];
try {
  tracked = execFileSync("git", ["ls-files", "-z"], { cwd: root, encoding: "utf8" }).split("\0").filter(Boolean);
} catch {
  tracked = files;
}
for (const rel of tracked) {
  if (isAllowed(rel)) continue;
  for (const segment of rel.split("/")) {
    for (const pattern of patterns) {
      if (pattern.re.test(segment)) hits.push(`${rel}: path ${pattern.name}`);
    }
  }
}

if (hits.length > 0) {
  console.error(`heir brand lint failed (${hits.length})`);
  for (const hit of hits) console.error(hit);
  process.exit(1);
}
console.log("heir brand lint passed");
