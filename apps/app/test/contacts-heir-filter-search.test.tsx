// @vitest-environment happy-dom
import { Effect } from "effect";
import { afterEach, describe, expect, it, vi } from "vitest";
import { Machine as Contacts } from "../gen/app__contacts.effect.vibe";
import { Machine as Shell } from "../gen/app__shell.effect.vibe";
import { showReviewedContact } from "../src/contacts/reads.vibe";
import { button, closeAll, drawn, fill, hardware, only, open, press, underAct, until } from "./heir.tsx";
import { heirImage } from "./fakes/scene.ts";

underAct();
afterEach(closeAll);

const listed = () => [...document.querySelectorAll<HTMLButtonElement>("[aria-label='Contacts'] button[aria-label]")].map((row) => row.getAttribute("aria-label")).filter((name) => name === "Maya Chen" || name === "Ben Ortiz");
const approved = () => Promise.resolve(true);

async function contacts() {
  const { heir } = await open(heirImage(), only("home", "assistant", "notice", "phone/stage", "view:Contacts", "view:Phone", "view:Messages"));
  await until(heir, heir.runtime, Shell, (state) => state.image && state.contacts);
  await drawn(() => heir.runtime.runPromise(Effect.flatMap(Shell, (shell) => shell.send({ type: "openView", view: "Contacts" }))));
  await until(heir, heir.runtime, Contacts, (state) => state.front && state.list.status === "Loaded" && state.rows === 2);
  return heir;
}

describe('Heir filter and non-filtering bar in Contacts (spec/app/contacts/index.md, "Filtering or changing the filter chip starts a new list")', () => {
  it("clears Heir's filter chip back to All contacts via the chip or Back, with no Search contacts button", async () => {
    const heir = await contacts();
    expect(await heir.runtime.runPromise(showReviewedContact({ type: "contact_show", query: "Ben" }, approved))).toEqual({ kind: "applied", result: { kind: "contact-show", status: "shown" } });
    await until(heir, heir.runtime, Contacts, (state) => state.sought && state.list.status === "Loaded" && state.rows === 1);
    await vi.waitFor(() => expect(button("Clear filter Ben")).toBeDefined());
    expect(button("Search contacts")).toBeUndefined();

    await press("Clear filter Ben");
    await until(heir, heir.runtime, Contacts, (state) => !state.sought && state.list.status === "Loaded" && state.rows === 2);
    await vi.waitFor(() => expect(listed().toSorted()).toEqual(["Ben Ortiz", "Maya Chen"]));
    expect(button("Clear filter Ben")).toBeUndefined();

    expect(await heir.runtime.runPromise(showReviewedContact({ type: "contact_show", query: "Maya" }, approved))).toEqual({ kind: "applied", result: { kind: "contact-show", status: "shown" } });
    await until(heir, heir.runtime, Contacts, (state) => state.sought && state.list.status === "Loaded" && state.rows === 1);
    await hardware("back");
    await until(heir, heir.runtime, Contacts, (state) => state.front && !state.sought && state.list.status === "Loaded" && state.rows === 2);
  });

  it("typing in the Ask Arthur bar on Contacts does not filter the contact list", async () => {
    const heir = await contacts();
    await fill("Ask Arthur", "Maya");
    expect([
      (await heir.runtime.runPromise(Effect.flatMap(Contacts, (machine) => machine.get()))).sought,
      listed().toSorted(),
      button("Search contacts"),
    ]).toEqual([false, ["Ben Ortiz", "Maya Chen"], undefined]);
  });
});
