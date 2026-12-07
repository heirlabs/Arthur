// @vitest-environment happy-dom
import { deviceTimeZone } from "@elizaos/plugin-calendar-client";
import { Effect } from "effect";
import { afterEach, describe, expect, it, vi } from "vitest";
import { Machine as Conversation } from "../gen/app__assistant.effect.vibe";
import { Machine as Contacts } from "../gen/app__contacts.effect.vibe";
import { Machine as Agent } from "../gen/app__contacts__agent.effect.vibe";
import { Machine as Shell } from "../gen/app__shell.effect.vibe";
import assistant from "../src/assistant/index.tsx";
import { propose } from "../src/contacts/requests.vibe";
import { civilDay, dayStart } from "../src/calendar/time.ts";
import { SlackDesk } from "../src/slack/desk.vibe";
import { TelegramDesk } from "../src/telegram/desk.vibe";
import { button, closeAll, drawn, fill, only, open, press, shownText, underAct, until } from "./heir.tsx";
import { heirImage } from "./fakes/scene.ts";
import { textReview } from "./fakes/text-review.ts";
import { reviewProposal } from "./review-support.tsx";

underAct();
afterEach(closeAll);

const HOUR_MS = 3_600_000;

async function openAskHeir(world: ReturnType<typeof heirImage>) {
  const { heir } = await open(
    world,
    only("home", "assistant", "assistant/contacts", "assistant/availability", "assistant/messaging", "view:Contacts", "overlay"),
  );
  const runtime = assistant.runtime(heir);
  await until(heir, heir.runtime, Shell, (state) => state.image);
  await until(heir, runtime, Conversation, (state) => state.ready && state.context.showing.tag === "Home");
  await vi.waitFor(() => expect(button("Open conversation")).toBeDefined());
  await press("Open conversation");
  await until(heir, heir.runtime, Shell, (state) => state.assistant === "Sheet");
  return { heir, runtime };
}

async function offerContactInReply(
  world: ReturnType<typeof heirImage>,
  review: ReturnType<typeof textReview>,
  prompt: string,
) {
  world.telephony.textReview = review;
  const { heir, runtime } = await openAskHeir(world);
  const beforeReads = review.pendingReads;
  world.ask.nextReplyChunks = ["You can also save these details as a contact."];
  world.ask.nextActions = () => [reviewProposal(review.proposal.id)];
  await fill("Message Arthur", prompt);
  await vi.waitFor(() => expect(button("Send")?.disabled).toBe(false));
  await press("Send");
  await until(heir, runtime, Conversation, (state) => review.pendingReads > beforeReads && state.turn.reply === "Complete");
  await vi.waitFor(() => expect(document.querySelector("[data-heir-contact-create]")).not.toBeNull());
  return { heir, runtime };
}

describe("Inline chat approvals in Ask Arthur", () => {
  it(`saves a contact Heir suggested with one tap on its card in chat (spec/app/contacts/index.md, "Story: Add or change a contact"; spec/app/assistant/cards.md, "A phone step's result chip stands under the reply that offered it, and a reply that only offered the review gives way to it")`, async () => {
    const world = heirImage();
    const review = textReview(world.notes.owner, "contact-create-1", {
      type: "contact_create",
      contact: {
        displayName: "Maya Lin",
        phoneNumbers: ["+14155550177"],
        emailAddresses: ["maya@example.com"],
      },
    });
    const { heir } = await offerContactInReply(world, review, "Summarize these details for me: Maya Lin, 415-555-0177, maya@example.com.");

    const cardText = document.querySelector("[data-heir-contact-create]")?.textContent ?? "";
    expect(cardText).toContain("New contact");
    expect(cardText).toContain("Maya Lin");
    expect(cardText).toContain("(415) 555-0177");
    expect(cardText).toContain("maya@example.com");
    expect(document.querySelector("[role=dialog]")).toBeNull();
    expect(world.telephony.people.some((person) => person.displayName === "Maya Lin")).toBe(false);

    await press("Save");
    await vi.waitFor(() => expect(world.telephony.people.some((person) => person.displayName === "Maya Lin")).toBe(true));
    await vi.waitFor(() => expect(shownText()).toContain("Contact saved."));
    const shellAfterSave = await heir.runtime.runPromise(Effect.flatMap(Shell, (machine) => machine.get()));
    expect(shellAfterSave.trail).toEqual([]);
    expect(shellAfterSave.assistant).toBe("Sheet");
  });

  it(`opens Heir's polished New contact sheet prefilled when tapping Edit on the inline card (spec/app/contacts/index.md, "A new contact the agent proposed opens the form holding what the owner gave")`, async () => {
    const world = heirImage();
    const review = textReview(world.notes.owner, "contact-create-2", {
      type: "contact_create",
      contact: { displayName: "Owen Park", phoneNumbers: ["+14155550199"] },
    });
    const { heir } = await offerContactInReply(world, review, "Owen Park gave me 415-555-0199. What number did he give me?");

    await press("Edit");
    // spec/app/contacts/index.md, "A new contact the agent proposed opens the form holding what the owner gave"
    await until(heir, heir.runtime, Contacts, (state) => state.front && state.form === "Proposed" && state.sheet.names === 1 && state.sheet.phones === 1);
    expect(document.querySelector('form[aria-label="New contact"] h1')?.textContent).toBe("New contact");
    expect(document.querySelector("textarea[aria-label='Notes']")?.className).toContain("resize-none");
  });

  it('renders Contact Update/Delete inline inside Ask Arthur when open and falls back to Sheet when closed (spec/app/contacts/agent.md, "Story: Approve what the agent asked"; spec/app/contacts/agent.md, "A change is shown line by line, and a removed value never reads as kept")', async () => {
    const world = heirImage();
    world.telephony.people = [
      {
        id: "42",
        displayName: "Alex Rivera",
        givenName: "Alex",
        familyName: "Rivera",
        phoneNumbers: [{ number: "+14155550142", type: "mobile" }],
        emailAddresses: [{ address: "alex@example.com", type: "work" }],
        revision: 1,
      },
    ];
    const { heir } = await openAskHeir(world);

    await heir.runtime.runPromise(propose({ type: "contact_update", query: "Alex Rivera", set: { phoneNumbers: ["+14155550199"] } }, true));
    await until(heir, heir.runtime, Agent, (state) => state.stage === "Shown" && state.contact === "42");

    const inlineCard = document.querySelector("[role=region][data-heir-review]");
    expect(inlineCard).not.toBeNull();
    expect(document.querySelector("[role=dialog][data-heir-review]")).toBeNull();
    const inlineText = inlineCard?.textContent ?? "";
    expect(inlineText).toContain("Change contact");
    expect(inlineText).toContain("Alex Rivera");
    expect(inlineText).toContain("Remove (415) 555-0142");
    expect(inlineText).toContain("Add (415) 555-0199");
    expect(inlineText).not.toContain("Needs approval");
    expect(button("Save changes to Alex Rivera")?.textContent).toBe("Save");
    expect(button("Decline")).toBeDefined();

    await press("Save changes to Alex Rivera");
    await until(heir, heir.runtime, Agent, (state) => state.stage === "Ended" && state.ending === "Done");
    expect(world.telephony.people[0]?.phoneNumbers[0]?.number).toBe("+14155550199");

    await heir.runtime.runPromise(Effect.flatMap(Shell, (machine) => machine.send({ type: "goBack" })));
    await until(heir, heir.runtime, Shell, (state) => state.assistant === "Bar");
    await heir.runtime.runPromise(propose({ type: "contact_delete", query: "Alex Rivera" }, true));
    await until(heir, heir.runtime, Agent, (state) => state.stage === "Shown" && state.contact === "42");
    expect(document.querySelector("[role=dialog][data-heir-review]")).not.toBeNull();
    expect(document.querySelector("[role=region][data-heir-review]")).toBeNull();
  });

  it(`renders Calendar Availability check and share inline inside Ask Arthur with zero floating dialog (spec/app/calendar/sharing.md, "Story: Choose the calendars and see the answer before it is shared"; spec/app/calendar/sharing.md, "The sheet offers the phone's calendars with none ticked, reads only the ticked ones, and shares only a free or busy answer it showed")`, async () => {
    const world = heirImage();
    const startMs = dayStart(civilDay(new Date(2026, 10, 24, 9).getTime())) + 13 * HOUR_MS;
    world.now = startMs - 4 * HOUR_MS;
    world.calendar.granted = true;
    world.calendar.phoneEvents.push({
      id: "busy-inline-1", calendarId: "local", title: "Team standup",
      begin: startMs, end: startMs + HOUR_MS, allDay: false, recurring: false,
    });
    const operation = {
      type: "calendar_availability" as const,
      start: new Date(startMs).toISOString(),
      end: new Date(startMs + HOUR_MS / 2).toISOString(),
      timeZone: deviceTimeZone(),
    };
    const review = textReview(world.notes.owner, "cal-avail-inline-1", operation);
    world.telephony.textReview = review;
    const { heir, runtime } = await openAskHeir(world);

    const beforeReads = review.pendingReads;
    world.ask.nextReplyChunks = ["Choose which calendars to check."];
    world.ask.nextActions = () => [{
      action: "PROPOSE_DEVICE_ACTION",
      data: { proposalId: review.proposal.id, state: "pending", executed: false, approvalRequired: true, awaitingUserInput: true },
    }];
    await fill("Message Arthur", "Am I free from 1pm to 1:30pm?");
    await vi.waitFor(() => expect(button("Send")?.disabled).toBe(false));
    await press("Send");
    await until(heir, runtime, Conversation, (state) => review.pendingReads > beforeReads && state.turn.reply === "Complete");

    await vi.waitFor(() => expect(button("Approve")).toBeDefined());
    await press("Approve");

    await vi.waitFor(() => expect(document.querySelector('[role="region"][aria-label="Calendars"]')).not.toBeNull());
    expect(document.querySelector('[role="dialog"][aria-label="Calendars"]')).toBeNull();
    const checkbox = [...document.querySelectorAll<HTMLButtonElement>("[role=checkbox]")].find(
      (one) => one.getAttribute("aria-label") === "Phone · On this phone",
    );
    await drawn(() => checkbox?.click());
    await press("Check");

    await vi.waitFor(() => expect(document.querySelector('[role="region"][aria-label="Share availability"]')).not.toBeNull());
    expect(document.querySelector('[role="dialog"][aria-label="Share availability"]')).toBeNull();
    const shareText = document.querySelector('[role="region"][aria-label="Share availability"]')?.textContent ?? "";
    expect(shareText).toContain("Busy");
    expect(shareText).toContain("Shares times only");
    expect(shareText.split("Busy").length - 1).toBe(1);
    expect(button("Share with agent")?.textContent).toBe("Share");

    await press("Share with agent");
    await vi.waitFor(() => expect(review.receipts).toHaveLength(1));
    await vi.waitFor(() => expect(shownText()).toContain("Shared your availability."));
  });

  it('renders inline Telegram and Slack Send draft cards in Ask Arthur with Edit, Send, and Decline (spec/app/telegram/index.md, "Story: Use my Telegram account on my phone"; spec/app/slack/index.md, "Story: Connect a Slack workspace from my phone")', async () => {
    const world = heirImage();
    Object.assign(world.telegram.status, {
      user: world.telegram.me,
      auth: { ...world.telegram.status.auth, stage: "Authenticated", account: 1, credentialRev: 1 },
    });
    world.telegram.proposal = { id: 7, chat: "user:2", title: "Alex Rivera", text: "On my way to the studio", revision: 1 };
    world.slack.accounts = [{ accountId: "T1", teamId: "T1", teamName: "Acme", userId: "U1", userName: "owner" }];
    world.slack.drafts = [
      { id: "slack-inline-1", accountId: "T1", teamName: "Acme", channel: "C1", destination: "#design", text: "Draft copy ready", revision: 1, phase: "open" },
    ];
    const { heir } = await openAskHeir(world);

    await drawn(() => heir.runtime.runPromise(Effect.flatMap(TelegramDesk, (desk) => desk.look())));
    await drawn(() => heir.runtime.runPromise(Effect.flatMap(SlackDesk, (desk) => desk.reload())));

    await vi.waitFor(() => expect(document.querySelector('[data-heir-review="assistant-telegram-proposal-7"]')).not.toBeNull());
    await vi.waitFor(() => expect(document.querySelector('[data-heir-review="assistant-slack-draft-slack-inline-1"]')).not.toBeNull());

    await drawn(() => document.querySelector<HTMLButtonElement>('[data-heir-review="assistant-telegram-proposal-7"] [data-heir-review-send]')?.click());
    await vi.waitFor(() => expect(world.telegram.sent.at(-1)).toEqual({ chat: "user:2", text: "On my way to the studio", key: "proposal:7:1" }));
    await vi.waitFor(() => expect(document.querySelector('[data-heir-review="assistant-telegram-proposal-7"]')).toBeNull());

    await press("Edit");
    await vi.waitFor(() => expect(document.querySelector('textarea[aria-label="Message to Acme · #design"]')).not.toBeNull());
    await fill("Message to Acme · #design", "Updated copy ready for review");
    await drawn(() => document.querySelector<HTMLButtonElement>('[data-heir-review="assistant-slack-draft-slack-inline-1"] [data-heir-review-send]')?.click());
    await vi.waitFor(() => expect(world.slack.drafts.find((one) => one.id === "slack-inline-1")?.phase).toBe("sent"));
    expect(world.slack.posted.at(-1)).toEqual({ channel: "C1", text: "Updated copy ready for review" });
    await vi.waitFor(() => expect(document.querySelector('[data-heir-review="assistant-slack-draft-slack-inline-1"]')).toBeNull());

    world.telegram.proposal = { id: 8, chat: "user:2", title: "Alex Rivera", text: "Ping later", revision: 1 };
    await drawn(() => heir.runtime.runPromise(Effect.flatMap(TelegramDesk, (desk) => desk.look())));
    await vi.waitFor(() => expect(document.querySelector('[data-heir-review="assistant-telegram-proposal-8"]')).not.toBeNull());
    await heir.runtime.runPromise(Effect.flatMap(Shell, (machine) => machine.send({ type: "goBack" })));
    await until(heir, heir.runtime, Shell, (state) => state.assistant === "Bar");
    await vi.waitFor(() => expect(document.querySelector('[data-heir-review="assistant-telegram-proposal-8"]')).toBeNull());
  });
});
