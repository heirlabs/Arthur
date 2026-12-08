import fs from "node:fs";
import path from "node:path";
import { describe, expect, it } from "vitest";

const REPO_ROOT = path.resolve(import.meta.dirname, "..");
const scripts = (JSON.parse(fs.readFileSync(path.join(REPO_ROOT, "package.json"), "utf8")) as { scripts: Record<string, string> }).scripts;
const ci = fs.readFileSync(path.join(REPO_ROOT, ".github/workflows/ci.yml"), "utf8");

/** The turbo tasks CI builds before it runs the app's tests (`Materialize app test dependencies`). */
function ciPrerequisites(): string[] {
  const step = /- name: Materialize app test dependencies\n\s+run: node vibestack\/spec\.ts tasks ([^\n]+)/.exec(ci);
  expect(step, "ci.yml names the app test dependencies it builds").not.toBeNull();
  return step![1].split(/\s+/).filter((word) => /#/.test(word));
}

describe("pnpm check", () => {
  it("builds what its types and tests stages read before it checks, as CI does", () => {
    const [prepare, check, ...rest] = scripts.check.split(" && ");
    expect(rest).toEqual([]);
    expect(check).toBe("node vibestack/spec.ts check");
    expect(prepare).toMatch(/^node vibestack\/spec\.ts tasks /);
    const tasks = prepare.split(/\s+/).filter((word) => /#/.test(word));
    expect(tasks).toEqual(ciPrerequisites());
  });
});
