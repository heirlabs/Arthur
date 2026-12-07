// @vitest-environment happy-dom
import { expect, it } from "vitest";
import { Machine as Composer } from "../gen/app__assistant__composer.effect.vibe";
import { Machine as Shell, showing } from "../gen/app__shell.effect.vibe";
import assistant from "../src/assistant/index.tsx";
import { button, fill, only, openOver, press, until } from "./heir.tsx";
import { elizaOwner, finishTurn, onScreen, raiseConversation } from "./eliza/conversation.ts";
import { elizaWorld } from "./eliza/world.vibe";

const owner = elizaOwner("navigation");

it.each([
  { prompt: "Open maps", name: "Maps", view: "maps" },
  { prompt: "Open notes", name: "Notes", view: "notes" },
  { prompt: "Open files", name: "Files", view: "files" },
  { prompt: "Open my inbox", name: "Inbox", view: "inbox" },
  { prompt: "Open Telegram", name: "Telegram", view: "telegram" },
  { prompt: "Open Slack", name: "Slack", view: "slack" },
] as const)('Open $name through Ask Arthur (spec/app/assistant/index.md, "Story: Let Heir open what it is talking about"; spec/app/shell/index.md, "Agent navigation shows an admitted app or Home, lowering Ask Heir only where it would hide it")', async ({ prompt, name, view }) => {
  const mine = owner();
  const { heir } = await openOver(elizaWorld(mine), only("home", "assistant", "notice", `view:${name}`));
  const chat = assistant.runtime(heir);
  await raiseConversation(heir, chat);
  await until(heir, chat, Composer, (state) => state.binding.owner > 0 && state.slot === "Open" && state.away === "Free" && !state.unsettled);
  await mine.script({ kind: "tool", name: "VIEWS", input: { view } }, prompt);
  await mine.script({ kind: "text", parts: [`[answer] Opening ${name}.`] }, prompt);
  await fill("Message Arthur", prompt);
  await onScreen(() => expect(button("Send")?.disabled).toBe(false));
  await press("Send");
  await until(heir, heir.runtime, Shell, (state) => showing(state, name));
  await finishTurn(heir, chat);
}, 300_000);
