import { defineConfig } from "vitest/config";

/** Runs only the journey that starts `pnpm dev` and fails before stopping it, as test/dev-server.test.ts asks. */
export default defineConfig({
  test: {
    root: import.meta.dirname,
    include: ["left-running.fixture.ts"],
    pool: "forks",
    testTimeout: 180_000,
  },
});
