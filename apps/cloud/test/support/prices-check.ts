import { spawn } from "node:child_process";
import { fileURLToPath } from "node:url";

const cloudPackage = fileURLToPath(new URL("../..", import.meta.url));

/**
 * What eliza's own `prices check` said and how it ended, for a profile file against a store, with the secrets in its environment.
 * Asynchronous: the payment catalog it reads is served from this same process.
 */
export function pricesChecked(profileFile: string, store: string, secrets: Readonly<Record<string, string>>, environment: "staging" | "production"): Promise<{ readonly status: number | null; readonly output: string }> {
  const main = `${cloudPackage}node_modules/@elizaos/cloud-worker/dist/src/main.js`;
  return new Promise((resolve, reject) => {
    const child = spawn(process.execPath, [main, "prices", "check", "--profile", profileFile, "--environment", environment, "--store", store], { cwd: cloudPackage, env: { ...process.env, ...secrets }, stdio: ["ignore", "pipe", "pipe"] });
    let output = "";
    child.stdout.on("data", (chunk: Buffer) => { output += chunk.toString("utf8"); });
    child.stderr.on("data", (chunk: Buffer) => { output += chunk.toString("utf8"); });
    child.on("error", reject);
    child.on("close", (status) => resolve({ status, output }));
  });
}
