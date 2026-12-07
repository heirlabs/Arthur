// spec/agent/index.md, "Slack signs the owner in through the phone's browser and Heir Cloud, and Telegram speaks as the app the build names"
import { afterEach, describe, expect, it, vi } from "vitest";
import { accountSettings, entrySource } from "../src/main.vibe";

afterEach(() => {
  vi.unstubAllEnvs();
});

describe("agent pack Telegram device model setting", () => {
  it("sets TELEGRAM_DEVICE_MODEL to HEIR and includes Telegram credentials only when both id and hash are given", () => {
    const cloud = "https://placeholder.heir.es";
    const hosted = [{ name: "@elizaos/plugin-telegram", module: "telegramAccountModule" }];
    const product = { name: "heir-apps", module: "heirAppsModuleWith" };

    vi.stubEnv("TELEGRAM_API_ID", "123456");
    vi.stubEnv("TELEGRAM_API_HASH", "test-dummy-value-5");
    const registered = accountSettings(cloud);
    expect(registered["@elizaos/plugin-telegram"]).toEqual([
      { setting: "TELEGRAM_DEVICE_MODEL", held: "HEIR", secret: false },
      { setting: "TELEGRAM_API_ID", held: "123456", secret: false },
      { setting: "TELEGRAM_API_HASH", held: "test-dummy-value-5", secret: true },
    ]);
    const registeredEntry = entrySource([], hosted, product, registered);
    expect(registeredEntry).toContain('["TELEGRAM_DEVICE_MODEL","HEIR",false]');
    expect(registeredEntry).toContain('["TELEGRAM_API_ID","123456",false]');
    expect(registeredEntry).toContain('["TELEGRAM_API_HASH","test-dummy-value-5",true]');

    vi.stubEnv("TELEGRAM_API_ID", "123456");
    vi.stubEnv("TELEGRAM_API_HASH", "");
    const partial = accountSettings(cloud);
    expect(partial["@elizaos/plugin-telegram"]).toEqual([
      { setting: "TELEGRAM_DEVICE_MODEL", held: "HEIR", secret: false },
    ]);
    const partialEntry = entrySource([], hosted, product, partial);
    expect(partialEntry).toContain('["TELEGRAM_DEVICE_MODEL","HEIR",false]');
    expect(partialEntry).not.toContain("TELEGRAM_API_ID");
    expect(partialEntry).not.toContain("TELEGRAM_API_HASH");
  });
});
