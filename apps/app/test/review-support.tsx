import { Effect } from "effect";
import { act } from "react";
import { expect, vi } from "vitest";
import { Machine as Composer } from "../gen/app__assistant__composer.effect.vibe";
import { Machine as Conversation } from "../gen/app__assistant.effect.vibe";
import * as Prefs from "../gen/app__settings__preferences.effect.vibe";
import * as Shell from "../gen/app__shell.effect.vibe";
import * as Voice from "../gen/app__voice.effect.vibe";
import type { Mount } from "../src/areas.ts";
import assistant from "../src/assistant/index.tsx";
import type { Heir } from "../src/runtime/area.tsx";
import { untimed } from "../src/runtime/reactor.vibe";
import * as From from "../src/runtime/senders.auth.vibe";
import { drawn, later, open, press, typeInto, until } from "./heir.tsx";
import type { Scene } from "./fakes/scene.ts";
import { alsoPending, type TextReviewScene } from "./fakes/text-review.ts";

type Area = ReturnType<typeof assistant.runtime>;

/** The agent's proposal of a device action the owner asked for in so many words, which runs without a review. */
export const directProposal = (proposalId: string) => ({
  action: "PROPOSE_DEVICE_ACTION",
  data: { proposalId, state: "pending", executed: false, approvalRequired: false, awaitingDeviceExecution: true, directRequest: true },
});

/** The agent's proposal of a device action that waits for the owner's review in chat. */
export const reviewProposal = (proposalId: string) => ({
  action: "PROPOSE_DEVICE_ACTION",
  data: { proposalId, state: "pending", executed: false, approvalRequired: true, awaitingUserInput: true },
});

/** The owner's turn the fake resident kept last: its conversation, its message and the request id Heir sent it with. */
export function lastOwnerTurn(world: Scene) {
  const chat = [...world.ask.kept].at(-1);
  const owner = chat?.[1].messages.at(-1);
  if (!chat || owner?.role !== "user") throw new Error("The fake resident did not retain the owner turn");
  return { conversationId: chat[0], messageId: owner.id, requestId: owner.clientMessageId };
}

/** Tie `review`'s proposal to the owner's last turn and propose it as asked for directly. */
export function bindDirect(world: Scene, review: TextReviewScene) {
  review.proposal.payload.requestMessageId = lastOwnerTurn(world).messageId;
  return [directProposal(review.proposal.id)];
}

/** Add a follow-up direct proposal for the owner's latest turn on `review`. */
export function proposeDirect(world: Scene, review: TextReviewScene, id: string, operation: Parameters<typeof alsoPending>[2]) {
  return () => {
    alsoPending(review, id, operation, lastOwnerTurn(world).messageId);
    return [directProposal(id)];
  };
}

/** Poll the phone's recorded device receipts while its clock advances. */
export function deviceReceipts(heir: Heir, review: TextReviewScene) {
  return expect.poll(async () => {
    await later(heir, 150);
    return review.receipts;
  }, { timeout: 10_000 });
}

/** Turn Ask before Heir acts to `askFirst`, as the owner does in Settings, once the preferences are read. */
export async function setAskFirst(heir: Heir, askFirst: boolean) {
  await until(heir, heir.runtime, Prefs.Machine, (s) => s.document.read.status === "Loaded");
  const current = await heir.runtime.runPromise(Effect.flatMap(Prefs.Machine, (m) => m.get()));
  if (current.askFirst !== askFirst) {
    await drawn(() => heir.runtime.runPromise(Effect.flatMap(Prefs.Machine, (m) => m.send({ type: "setAskFirst", askFirst, at: untimed }, From.owner))));
    await until(heir, heir.runtime, Prefs.Machine, (s) => s.askFirst === askFirst);
  }
}

/** Open Heir over `world` with Ask Arthur ready and Ask before Heir acts at `askFirst`, raised to its Sheet when `sheet`. */
export async function openAssistant(world: Scene, mounts: readonly Mount[], { askFirst, sheet }: { readonly askFirst: boolean; readonly sheet: boolean }) {
  const { heir, close } = await open(world, mounts);
  const area = assistant.runtime(heir);
  await until(heir, area, Composer, (s) => s.slot === "Open");
  await until(heir, area, Conversation, (s) => s.ready && s.observing);
  await until(heir, heir.runtime, Shell.Machine, (s) => s.image);
  await setAskFirst(heir, askFirst);
  if (sheet) {
    await drawn(() => heir.runtime.runPromise(Effect.flatMap(Shell.Machine, (m) => m.send({ type: "raise", detent: "Sheet" }))));
    await until(heir, heir.runtime, Shell.Machine, (s) => s.assistant === "Sheet");
  }
  return { heir, area, close };
}

/** Type `text` into Ask Arthur's composer and press Send once the draft is kept. */
export async function submitTyped(heir: Heir, area: Area, text: string) {
  act(() => {
    const box = document.querySelector<HTMLTextAreaElement>("textarea[aria-label='Message Arthur']");
    if (!box) throw new Error("no composer");
    typeInto(box, text);
  });
  await until(heir, area, Composer, (s) => s.draft.sync === "Kept");
  await press("Send");
}

/** Type `text` into Ask Arthur's composer, send it and wait for the reply to complete. */
export async function sendTyped(heir: Heir, area: Area, text: string) {
  await drawn(() => vi.waitFor(() => expect(document.querySelector("textarea[aria-label='Message Arthur']")).not.toBeNull()));
  await submitTyped(heir, area, text);
  await until(heir, area, Conversation, (s) => s.turn.reply === "Complete");
}

/** Grant the microphone and start Talk, waiting until voice listens with the microphone on. */
export async function startVoice(heir: Heir, area: Area) {
  await until(heir, area, Voice.Machine, (s) => s.warmed);
  await drawn(() => area.runPromise(Effect.flatMap(Voice.Machine, (m) => m.send({ type: "permissionChanged", grant: "Granted" }))));
  await drawn(() => area.runPromise(Effect.flatMap(Voice.Machine, (m) => m.send({ type: "startTalking", now: untimed }))));
  await until(heir, area, Voice.Machine, (s) => s.phase === "Listening" && s.mic === "On");
}

/** The owner says `text`, as the phone's live capture hears it in a final transcript. */
export function speak(world: Scene, text: string) {
  world.voice.emitLocal?.("liveCaptureTranscript", {
    captureId: world.voice.activeMicSession,
    final: { turnId: `turn-${world.ask.said.length + 1}`, text, mode: "device" },
  });
}

/** Every Approve button drawn. */
export const approveButtons = () => [...document.querySelectorAll("button")].filter((one) => one.textContent === "Approve");
