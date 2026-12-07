// spec/app/assistant/search.md, "Search from a closed Contact remembers the card that opened it"
import type { Heir } from "../runtime/ui.tsx";

/** Ask the existing Assistant search owner to open over this card. */
export function searchFromContact(heir: Heir, route: number, person: string): void {
  void Promise.all([import("./index.tsx"), import("./assistant.vibe")])
    .then(([{ default: assistant }, { openContactChatSearch }]) => assistant.runtime(heir).runPromiseExit(openContactChatSearch(route, person)))
    .catch(() => undefined);
}

/** Open the existing file review above exactly the Contact that supplied this action. */
export function attachFromContact(heir: Heir, route: number, person: string): void {
  void Promise.all([import("./index.tsx"), import("./attachment-picker.vibe")])
    .then(([{ default: assistant }, { openContactAttachmentPicker }]) => assistant.runtime(heir).runPromiseExit(openContactAttachmentPicker(route, person)))
    .catch(() => undefined);
}
