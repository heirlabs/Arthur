// spec/app/home/tiles.md, "What was saved comes back as it was saved, an empty Home included; with no record Home shows its defaults"
import { Effect } from "effect";
import { expect, it } from "vitest";
import { parsedTiles, savedKey, written } from "../src/home/saved.vibe";

it("Preserves the owner's tile selection when upgrading an earlier launcher record", async () => {
  const legacy = (keys: readonly string[], version: 1 | 2 = 1, defaultPolicy?: "heir-apps") => Effect.runPromise(parsedTiles((key) =>
    Effect.succeed(key === "heir.launcher.favorites.v1" ? JSON.stringify({ version, keys, defaultPolicy }) : undefined)));

  const supplemental = await legacy(["heir:settings", "com.example.reader", "heir:notes"]);
  expect(supplemental.found).toBe("Saved");
  expect(supplemental.tiles).toEqual([
    { tag: "Own", view: "Settings" },
    { tag: "Installed", app: "com.example.reader" },
    { tag: "Own", view: "Notes" },
    ...["Phone", "Messages", "Inbox", "Telegram", "Slack", "Calendar", "Clock", "Reminders", "Browser", "Camera", "Photos", "Maps", "Files", "Workflows"]
      .map((view) => ({ tag: "Own", view })),
  ]);

  const pixel = await legacy("phone messages inbox calendar browser camera photos maps notes contacts files automations settings"
    .split(" ").map((app) => `heir:${app}`), 2, "heir-apps");
  expect(pixel).toEqual({
    found: "Saved",
    tiles: ["Phone", "Messages", "Inbox", "Telegram", "Slack", "Calendar", "Clock", "Reminders", "Browser", "Camera", "Photos", "Maps", "Notes", "Files", "Workflows", "Settings"]
      .map((view) => ({ tag: "Own", view })),
  });

  const selected = await legacy(["heir:wallet", "heir:clock", "heir:reminders", "heir:telegram", "heir:slack", "heir:notes"]);
  expect(selected.tiles.slice(0, 6)).toEqual([
    { tag: "Own", view: "Wallet" },
    { tag: "Own", view: "Clock" },
    { tag: "Own", view: "Reminders" },
    { tag: "Own", view: "Telegram" },
    { tag: "Own", view: "Slack" },
    { tag: "Own", view: "Notes" },
  ]);
  expect(selected.tiles.filter((tile) => tile.tag === "Own" && tile.view === "Wallet")).toHaveLength(1);

  const sunday = await legacy(["heir:files", "heir:inventory", "heir:automations"]);
  expect(sunday.tiles.slice(0, 3)).toEqual([{ tag: "Own", view: "Files" }, { tag: "Own", view: "Wallet" }, { tag: "Own", view: "Workflows" }]);

  const own = (...views: string[]) => views.map((view) => ({ tag: "Own", view }));
  const upgradedTiles = own("Inbox", "Calendar", "Clock", "Reminders", "Notes");

  const legacyV2 = await legacy(["heir:inbox", "heir:calendar", "heir:notes"], 2);
  expect(legacyV2).toEqual({ found: "Saved", tiles: upgradedTiles });

  const customizedV2 = await legacy(["heir:settings", "heir:notes", "heir:clock", "heir:reminders"], 2, "heir-apps");
  expect(customizedV2).toEqual({ found: "Saved", tiles: own("Settings", "Notes", "Clock", "Reminders") });

  const saved = (raw: string) => Effect.runPromise(parsedTiles((key) => Effect.succeed(key === savedKey ? raw : undefined)));

  const preClockV1 = await saved(JSON.stringify({
    version: 1,
    tiles: [{ tag: "Own", view: "Inbox" }, { tag: "Own", view: "Calendar" }, { tag: "Own", view: "Notes" }],
  }));
  expect(preClockV1).toEqual({ found: "Saved", tiles: upgradedTiles });

  const noCalendarV1 = await saved(JSON.stringify({
    version: 1,
    tiles: [{ tag: "Own", view: "Notes" }, { tag: "Own", view: "Files" }],
  }));
  expect(noCalendarV1).toEqual({
    found: "Saved",
    tiles: own("Notes", "Files", "Clock", "Reminders"),
  });

  for (const version of [2, 3]) {
    for (const tiles of [own("Inbox", "Calendar", "Reminders", "Workflows", "Settings"), own("Wallet", "Inbox", "Settings"), []]) {
      expect(await saved(JSON.stringify({ version, tiles }))).toEqual({ found: "Saved", tiles });
    }
  }

  const explicit = await saved(written([{ tag: "Own", view: "Notes" }]));
  expect(explicit).toEqual({ found: "Saved", tiles: own("Notes") });

  const duplicates = own("Notes", "Notes");
  for (const version of [1, 2]) {
    expect(await saved(JSON.stringify({ version, tiles: duplicates }))).toEqual({ found: "Saved", tiles: duplicates });
  }
});
