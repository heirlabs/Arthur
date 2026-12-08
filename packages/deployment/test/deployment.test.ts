// spec/cloud/index.md, "Story: Know which cloud the app talks to"
import { describe, expect, it } from "@effect/vitest";
import { Effect } from "effect";
import { deployment } from "../src/deployment.vibe";

describe(`the deployments (spec/cloud/index.md, "Story: Know which cloud the app talks to")`, () => {
  it("names the cloud of each environment, and refuses a name it does not hold", async () => {
    const rows = await Effect.runPromise(Effect.all(["local", "staging", "production"].map(deployment)));
    expect(rows).toEqual([
      { kind: "local", profile: "staging" },
      { kind: "hosted", profile: "staging", cloud: "https://api.staging.placeholder.heir.es", appLinkHost: "staging.placeholder.heir.es" },
      { kind: "hosted", profile: "production", cloud: "https://api.placeholder.heir.es", appLinkHost: "placeholder.heir.es" },
    ]);
    const refused = await Effect.runPromise(Effect.flip(deployment("preview")));
    expect(refused).toMatchObject({ _tag: "UnknownDeployment", name: "preview" });
  });
});
