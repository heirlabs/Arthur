import fs from "node:fs";
import { test } from "vitest";
import { pnpmDev } from "../../eliza/dev.ts";

/** As a journey does when its browser cannot start: `pnpm dev` is up, and the test throws before it stops it. */
test("starts pnpm dev, then fails before stopping it", async () => {
  const { origin } = await pnpmDev({ HEIR_FAKES: "1" });
  fs.writeFileSync(process.env.DEV_LEFT_RUNNING_ORIGIN!, origin);
  throw new Error("the browser did not start");
});
