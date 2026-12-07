// @vitest-environment happy-dom
// spec/app/assistant/context.md, "A turn reports the assistant overlay height from the shell detent and dock state, only when the screen is not sensitive and the peer takes optional fields"
import { Effect } from "effect";
import { afterEach, describe, expect, it } from "vitest";
import { Machine as Conversation } from "../gen/app__assistant.effect.vibe";
import { Machine as Chats } from "../gen/app__assistant__chats.effect.vibe";
import { Machine as Composer } from "../gen/app__assistant__composer.effect.vibe";
import { Machine as Dock } from "../gen/app__assistant__dock.effect.vibe";
import * as Prefs from "../gen/app__settings__preferences.effect.vibe";
import { type Detent, Machine as Shell, type View } from "../gen/app__shell.effect.vibe";
import * as Voice from "../gen/app__voice.effect.vibe";
import type { Mount } from "../src/areas.ts";
import assistant from "../src/assistant/index.tsx";
import { Talk } from "../src/assistant/talk.vibe";
import { MessagingBridge } from "../src/messaging/bridge.vibe";
import { closeAll, drawn, fill, open, press, underAct, until } from "./heir.tsx";
import { prepared } from "./fakes/notes.ts";
import { scene, type Scene } from "./fakes/scene.ts";
import * as From from "../src/runtime/senders.auth.vibe";

underAct();
afterEach(closeAll);

const mounts: Mount[] = [{ at: "assistant", load: () => import("../src/assistant/index.tsx") }];

type ObservedMeta = {
  readonly observation?: {
    readonly view?: string;
    readonly sensitive?: boolean;
    readonly chatHeight?: string;
  };
};

function metaAt(world: Scene, index: number): ObservedMeta | undefined {
  return world.ask.metadata?.[index] as ObservedMeta | undefined;
}

function speakUtterance(world: Scene, text: string, turnId: string): void {
  world.voice.emitLocal?.("liveCaptureTranscript", {
    captureId: world.voice.activeMicSession,
    final: { turnId, text, mode: "device" },
  });
}

async function speakAndWait(
  heir: Awaited<ReturnType<typeof open>>["heir"],
  area: ReturnType<typeof assistant.runtime>,
  world: Scene,
  text: string,
  turnId: string,
) {
  const before = (await area.runPromise(Effect.flatMap(Voice.Machine, (m) => m.get()))).sent;
  speakUtterance(world, text, turnId);
  await until(heir, area, Voice.Machine, (s) => s.sent > before && s.phase === "Listening" && s.mic === "On");
}

async function sendFromCurrentHeight(
  heir: Awaited<ReturnType<typeof open>>["heir"],
  area: ReturnType<typeof assistant.runtime>,
  text: string,
  expectedTurn: number,
) {
  await until(heir, area, Composer, (s) => s.slot === "Open" && s.away === "Free" && s.draft.sync !== "Saving");
  await until(heir, area, Conversation, (s) => s.ready && s.observing && s.turn.reply !== "Streaming");
  await drawn(() => area.runPromise(Effect.flatMap(Talk, ({ board }) => Effect.sync(() => {
    board.hold(text);
    board.type("");
  }))));
  await drawn(() => area.runPromise(Effect.flatMap(Composer, (m) => m.send({ type: "edit", blank: false, long: false }))));
  await until(heir, area, Composer, (s) => s.away === "Free" && s.editor.text && s.draft.sync !== "Saving");
  await drawn(() => area.runPromise(Effect.flatMap(Composer, (m) => m.send({ type: "hold", askable: true }))));
  await until(heir, area, Conversation, (s) => s.turn.send.id === expectedTurn && s.turn.reply === "Complete");
  await until(heir, area, Composer, (s) => s.away === "Free" && s.draft.sync !== "Saving");
}

async function setShell(
  heir: Awaited<ReturnType<typeof open>>["heir"],
  view: View | undefined,
  detent: Detent,
) {
  // spec/app/shell/index.md, "Home leaves every app and the drawer at once, and keeps Ask Heir's sheet or typing over Home"
  const home = () => drawn(() => heir.runtime.runPromise(Effect.ignore(Effect.flatMap(Shell, (m) => m.send({ type: "goHome" })))));
  await home();
  await home();
  await until(heir, heir.runtime, Shell, (s) => s.trail.length === 0 && s.assistant === "Bar");
  if (view !== undefined) {
    await drawn(() => heir.runtime.runPromise(Effect.flatMap(Shell, (m) => m.send({ type: "openView", view }))));
    await until(heir, heir.runtime, Shell, (s) => s.trail.at(-1) === view && s.assistant === "Bar");
  }
  if (detent !== "Bar") {
    await drawn(() => heir.runtime.runPromise(Effect.flatMap(Shell, (m) => m.send({ type: "raise", detent }))));
    await until(heir, heir.runtime, Shell, (s) => s.assistant === detent);
  }
}

async function tuckBar(
  heir: Awaited<ReturnType<typeof open>>["heir"],
  area: ReturnType<typeof assistant.runtime>,
) {
  await drawn(() => area.runPromise(Effect.flatMap(Dock, (m) => m.send({ type: "press", detent: "Bar", now: 100 }))));
  await drawn(() => area.runPromise(Effect.flatMap(Dock, (m) => m.send({ type: "drag" }))));
  await drawn(() => area.runPromise(Effect.flatMap(Dock, (m) => m.send({ type: "release", direction: "Down", flick: false, height: 100, floor: 80, full: 800, now: 200 }))));
  await until(heir, area, Dock, (s) => s.tucked);
}

async function openHeightWorld(signedIn = true) {
  const world = { ...scene(), phone: true, ...(signedIn ? {} : { signedIn: false }) };
  world.ask.metadata = [];
  const { heir } = await open(world, mounts);
  const area = assistant.runtime(heir);
  await until(heir, area, Conversation, (s) => s.ready && s.observing);
  await until(heir, area, Composer, (s) => s.slot === "Open");
  return { world, heir, area };
}

describe("observation.chatHeight", () => {
  // spec/app/assistant/context.md, "A turn reports the assistant overlay height from the shell detent and dock state, only when the screen is not sensitive and the peer takes optional fields"
  it("reports bar, typing, sheet, full, and hidden across typed turns", async () => {
    const { world, heir, area } = await openHeightWorld();

    await fill("Message Arthur", "Open the sheet from Home");
    await press("Send");
    await until(heir, area, Conversation, (s) => s.turn.send.id === 1 && s.turn.reply === "Complete");
    await until(heir, area, Chats, (s) => s.chosen > 0);
    expect(metaAt(world, 0)?.observation).toMatchObject({ view: "home", sensitive: false, chatHeight: "sheet" });

    await setShell(heir, undefined, "Bar");
    await until(heir, area, Dock, (s) => !s.tucked);
    await sendFromCurrentHeight(heir, area, "From resting Home bar", 2);
    expect(metaAt(world, 1)?.observation).toMatchObject({ view: "home", sensitive: false, chatHeight: "bar" });

    await setShell(heir, undefined, "Typing");
    await sendFromCurrentHeight(heir, area, "While typing on Home", 3);
    expect(metaAt(world, 2)?.observation).toMatchObject({ view: "home", sensitive: false, chatHeight: "typing" });

    await setShell(heir, undefined, "Full");
    await sendFromCurrentHeight(heir, area, "From full screen chat", 4);
    expect(metaAt(world, 3)?.observation).toMatchObject({ view: "home", sensitive: false, chatHeight: "full" });

    await setShell(heir, undefined, "Bar");
    await tuckBar(heir, area);
    await sendFromCurrentHeight(heir, area, "From tucked Home pill", 5);
    expect(metaAt(world, 4)?.observation).toMatchObject({ view: "home", sensitive: false, chatHeight: "hidden" });

    await setShell(heir, "Notes", "Bar");
    await until(heir, area, Conversation, (s) => s.context.showing.tag === "App" && s.context.showing.view === "Notes");
    await sendFromCurrentHeight(heir, area, "From Notes pill", 6);
    expect(metaAt(world, 5)?.observation).toMatchObject({ view: "notes", sensitive: false, chatHeight: "hidden" });

    await setShell(heir, "Browser", "Bar");
    await until(heir, area, Conversation, (s) => s.context.showing.tag === "App" && s.context.showing.view === "Browser");
    await until(heir, area, Dock, (s) => !s.tucked);
    await sendFromCurrentHeight(heir, area, "From Browser resting bar", 7);
    expect(metaAt(world, 6)?.observation).toMatchObject({ view: "browser", sensitive: false, chatHeight: "bar" });

    await drawn(() => heir.runtime.runPromise(Effect.flatMap(Shell, (m) => m.send({ type: "admit", image: true, contacts: true }))));
    await setShell(heir, "Phone", "Bar");
    await until(heir, area, Conversation, (s) => s.context.showing.tag === "App" && s.context.showing.view === "Phone");
    await sendFromCurrentHeight(heir, area, "From Phone bar app", 8);
    expect(metaAt(world, 7)?.observation).toMatchObject({ view: "phone", sensitive: false, chatHeight: "hidden" });
  });

  // spec/app/assistant/context.md, "A turn reports the assistant overlay height from the shell detent and dock state, only when the screen is not sensitive and the peer takes optional fields"; spec/app/assistant/context.md, "A spoken turn carries what a typed turn sent at that moment would, the view claim included"
  it("reports the live overlay height on spoken turns across bar, tucked hidden, notes hidden, typing, sheet, and full", async () => {
    const { world, heir, area } = await openHeightWorld(false);
    await until(heir, area, Voice.Machine, (s) => s.warmed);

    await press("Talk");
    await until(heir, area, Voice.Machine, (s) => s.phase === "Listening" && s.mic === "On");

    await speakAndWait(heir, area, world, "Spoken at resting bar", "turn-1");
    expect(metaAt(world, 0)?.observation).toMatchObject({ view: "home", sensitive: false, chatHeight: "bar" });

    await setShell(heir, undefined, "Typing");
    await speakAndWait(heir, area, world, "Spoken while typing", "turn-2");
    expect(metaAt(world, 1)?.observation).toMatchObject({ view: "home", sensitive: false, chatHeight: "typing" });

    await setShell(heir, undefined, "Sheet");
    await speakAndWait(heir, area, world, "Spoken over sheet", "turn-3");
    expect(metaAt(world, 2)?.observation).toMatchObject({ view: "home", sensitive: false, chatHeight: "sheet" });

    await setShell(heir, undefined, "Full");
    await speakAndWait(heir, area, world, "Spoken in full chat", "turn-4");
    expect(metaAt(world, 3)?.observation).toMatchObject({ view: "home", sensitive: false, chatHeight: "full" });

    await setShell(heir, "Notes", "Bar");
    await until(heir, area, Conversation, (s) => s.context.showing.tag === "App" && s.context.showing.view === "Notes");
    // spec/app/voice/index.md, "Talk keeps talking wherever the owner or the conversation goes, and follows only the navigation it asked for"
    await until(heir, area, Voice.Machine, (s) => s.phase === "Listening" && s.mic === "On");
    await speakAndWait(heir, area, world, "Spoken from Notes pill", "turn-5");
    expect(metaAt(world, 4)?.observation).toMatchObject({ view: "notes", sensitive: false, chatHeight: "hidden" });

    await setShell(heir, undefined, "Bar");
    await press("Stop voice conversation");
    await until(heir, area, Voice.Machine, (s) => s.phase === "Idle");
    await until(heir, area, Dock, (s) => !s.voice);
    await tuckBar(heir, area);
    await press("Talk");
    await until(heir, area, Voice.Machine, (s) => s.phase === "Listening" && s.mic === "On");
    await speakAndWait(heir, area, world, "Check tomorrow's forecast", "turn-6");
    expect(metaAt(world, 5)?.observation).toMatchObject({ view: "home", sensitive: false, chatHeight: "hidden" });
  });

  // spec/app/shell/index.md, "Agent navigation shows an admitted app or Home, lowering Ask Heir only where it would hide it"; spec/app/assistant/index.md, "A complete reply may take the owner Home, once, as it may open a view"
  it("a typed reply that goes Home or opens a view lowers a raised Ask Arthur only where it would hide that view", async () => {
    const { world, heir, area } = await openHeightWorld();
    await fill("Message Arthur", "Hello");
    await press("Send");
    await until(heir, area, Conversation, (s) => s.turn.send.id === 1 && s.turn.reply === "Complete");
    await until(heir, area, Chats, (s) => s.chosen > 0);
    const shell = () => heir.runtime.runPromise(Effect.flatMap(Shell, (m) => m.get()));
    const navigating = async (text: string, viewId: string, turn: number) => {
      world.ask.nextReplyChunks = ["Opening it."];
      world.ask.nextActions = (metadata) => [prepared(String((metadata as { viewClientId?: unknown }).viewClientId), viewId, false)];
      await sendFromCurrentHeight(heir, area, text, turn);
      await until(heir, area, Conversation, (s) => s.opening.id === turn && s.opening.outcome !== "Sent");
      expect((await area.runPromise(Effect.flatMap(Conversation, (m) => m.get()))).opening.outcome).toBe("Confirmed");
      return shell();
    };

    // spec/app/shell/index.md, "Agent navigation shows an admitted app or Home, lowering Ask Heir only where it would hide it": Full at Home lowers so Home shows.
    await setShell(heir, undefined, "Full");
    expect(await navigating("go home", "home", 2)).toMatchObject({ trail: [], drawer: false, assistant: "Bar" });
    expect(metaAt(world, 1)?.observation).toMatchObject({ view: "home", chatHeight: "full" });

    // spec/app/shell/index.md, "Agent navigation shows an admitted app or Home, lowering Ask Heir only where it would hide it": a sheet over Home asked for Home lowers too.
    await setShell(heir, undefined, "Sheet");
    expect(await navigating("go home", "home", 3)).toMatchObject({ trail: [], assistant: "Bar" });
    expect(metaAt(world, 2)?.observation).toMatchObject({ view: "home", chatHeight: "sheet" });

    // spec/app/shell/index.md, "Agent navigation shows an admitted app or Home, lowering Ask Heir only where it would hide it": a sheet over Calendar asked for Calendar lowers; Full over Calendar asked for Notes opens Notes with Ask Arthur lowered.
    await setShell(heir, "Calendar", "Sheet");
    expect(await navigating("show my calendar", "calendar", 4)).toMatchObject({ trail: ["Calendar"], assistant: "Bar" });
    await setShell(heir, "Calendar", "Full");
    expect(await navigating("open notes", "notes", 5)).toMatchObject({ trail: ["Calendar", "Notes"], assistant: "Bar" });

    // spec/app/shell/index.md, "Agent navigation shows an admitted app or Home, lowering Ask Heir only where it would hide it": a sheet stays raised when the view it opens is in sight above it, as in v119.
    await setShell(heir, "Calendar", "Sheet");
    expect(await navigating("open notes", "notes", 6)).toMatchObject({ trail: ["Calendar", "Notes"], assistant: "Sheet" });
    await setShell(heir, "Calendar", "Sheet");
    expect(await navigating("go home", "home", 7)).toMatchObject({ trail: [], assistant: "Sheet" });
  });

  // spec/app/assistant/context.md, "A turn reports the assistant overlay height from the shell detent and dock state, only when the screen is not sensitive and the peer takes optional fields"
  it("omits chatHeight on sensitive screens and omits observation for unsupported peers", async () => {
    const sensitiveWorld = scene();
    sensitiveWorld.ask.metadata = [];
    const { heir: sensitiveHeir } = await open(sensitiveWorld, mounts);
    const sensitiveArea = assistant.runtime(sensitiveHeir);
    const bridge = sensitiveHeir.runtime.runSync(MessagingBridge);
    await until(sensitiveHeir, sensitiveArea, Conversation, (s) => s.ready && s.observing);
    await until(sensitiveHeir, sensitiveArea, Composer, (s) => s.slot === "Open");
    await until(sensitiveHeir, sensitiveHeir.runtime, Prefs.Machine, (s) => s.document.read.status === "Loaded");
    await setShell(sensitiveHeir, "Telegram", "Full");
    const conversation = { id: "chat-9", title: "Morgan", kind: "direct" as const, muted: false, unreadCount: 1 };
    const recentMessages = [{ id: "m9", sender: "Morgan", at: 2000, text: "Ping me later", isOwn: false }];
    await drawn(() => bridge.publishContext("Telegram", { platform: "telegram", authenticated: true, sensitive: false, pane: "conversation", accountLabel: "@me", conversation, recentMessages }));
    await until(sensitiveHeir, sensitiveArea, Conversation, (s) => s.context.showing.tag === "App" && s.context.showing.view === "Telegram" && !s.context.sensitive && s.context.selected);
    await drawn(() => sensitiveHeir.runtime.runPromise(Effect.flatMap(Prefs.Machine, (m) => m.send({ type: "setShare", share: "TelegramContext", on: false, at: 0 }, From.owner))));
    await until(sensitiveHeir, sensitiveHeir.runtime, Prefs.Machine, (s) => !Prefs.allows(s, "TelegramContext"));
    await fill("Message Arthur", "Hello from private Telegram");
    await press("Send");
    await until(sensitiveHeir, sensitiveArea, Conversation, (s) => s.turn.send.id === 1 && s.turn.reply === "Complete");
    await until(sensitiveHeir, sensitiveArea, Composer, (s) => s.away === "Free" && s.draft.sync !== "Saving");
    const sensitiveObs = metaAt(sensitiveWorld, 0)?.observation;
    expect(sensitiveObs).toMatchObject({ view: "telegram", sensitive: true });
    expect(sensitiveObs?.chatHeight).toBeUndefined();

    await drawn(() => sensitiveHeir.runtime.runPromise(Effect.flatMap(Prefs.Machine, (m) => m.send({ type: "setShare", share: "TelegramContext", on: true, at: 1 }, From.owner))));
    await until(sensitiveHeir, sensitiveHeir.runtime, Prefs.Machine, (s) => Prefs.allows(s, "TelegramContext"));
    await fill("Message Arthur", "Hello from shared Telegram");
    await press("Send");
    await until(sensitiveHeir, sensitiveArea, Conversation, (s) => s.turn.send.id === 2 && s.turn.reply === "Complete");
    expect(metaAt(sensitiveWorld, 1)?.observation).toMatchObject({ view: "telegram", sensitive: false, chatHeight: "full" });
    await closeAll();

    const unsupportedWorld = scene();
    unsupportedWorld.ask.metadata = [];
    unsupportedWorld.ask.noOptionalFields = true;
    const { heir: unsupportedHeir } = await open(unsupportedWorld, mounts);
    const unsupportedArea = assistant.runtime(unsupportedHeir);
    await until(unsupportedHeir, unsupportedArea, Conversation, (s) => s.ready && s.support.status === "Loaded" && !s.observing);
    await until(unsupportedHeir, unsupportedArea, Composer, (s) => s.slot === "Open");
    await setShell(unsupportedHeir, undefined, "Full");
    await fill("Message Arthur", "Hello older peer");
    await press("Send");
    await until(unsupportedHeir, unsupportedArea, Conversation, (s) => s.turn.send.id === 1 && s.turn.reply === "Complete");
    expect(metaAt(unsupportedWorld, 0)?.observation).toBeUndefined();
  });
});
