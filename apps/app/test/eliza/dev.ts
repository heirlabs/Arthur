import { spawn } from "node:child_process";
import { Socket } from "node:net";
import path from "node:path";
import readline from "node:readline";

/**
 * Start `pnpm dev` in apps/app with `env` added, once it says where it serves: that origin, and how to stop it.
 *
 * The server runs in its own process group and is stopped with it. It shares no pipe with the test run: its output is
 * read here and passed on, so a server left running cannot hold the runner's stderr open and keep the run from ending.
 * It is stopped when this process exits too, for a journey that throws before it calls `stop`.
 */
export async function pnpmDev(env: Record<string, string> = {}): Promise<{ origin: string; stop: () => void }> {
  const root = path.join(import.meta.dirname, "../..");
  const dev = spawn("pnpm", ["run", "dev"], { cwd: root, env: { ...process.env, ...env, FORCE_COLOR: "0", NO_COLOR: "1", BROWSER: "none" }, stdio: ["ignore", "pipe", "pipe"], detached: true });
  dev.stderr.on("data", (chunk: Buffer) => process.stderr.write(chunk));
  let stopped = false;
  const stop = () => {
    if (stopped) return;
    stopped = true;
    process.off("exit", stop);
    try {
      process.kill(-dev.pid!, "SIGTERM");
    } catch (cause) {
      // The group has already ended: the server stopped on its own.
      if ((cause as NodeJS.ErrnoException).code !== "ESRCH") throw cause;
    }
  };
  process.once("exit", stop);
  const origin = await new Promise<string>((done, fail) => {
    readline.createInterface({ input: dev.stdout }).on("line", (line) => {
      const at = /https?:\/\/localhost:\d+/.exec(line)?.[0];
      if (at) done(at);
    });
    dev.once("close", (code) => fail(new Error(`pnpm dev ended with ${code}`)));
  }).catch((cause: unknown) => {
    stop();
    throw cause;
  });
  dev.unref();
  // A child's pipes are sockets; unref them so they do not hold this process open either.
  for (const pipe of [dev.stdout, dev.stderr]) if (pipe instanceof Socket) pipe.unref();
  return { origin, stop };
}
