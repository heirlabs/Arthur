import { memo } from "react";
import { Mark } from "../Mark.tsx";

export type AssistantDeviceReceiptProps = {
  /** How the phone step the owner approved ended, in a sentence. */
  text: string;
};

/**
 * The result of a phone step the owner approved, as Sunday's v119 drew it under the review (Heir 45f6bed30:
 * `prototype/agent-adapter.ts:2840`, `prototype/template.html:4534`, `prototype/phone.css:442-444` and `:953`): one of
 * Heir's lines, its 18 px mark and then a quiet grey chip with a Heir blue bar at its start that fills the rest of the
 * row, so it starts in the column of Heir's reply text. It is not a reply of the agent's: it opens nothing and asks nothing.
 */
export const AssistantDeviceReceipt = memo(function AssistantDeviceReceipt({ text }: AssistantDeviceReceiptProps) {
  return (
    <div data-heir-agent-line="" className="flex w-full max-w-full items-start gap-2.5">
      <span aria-hidden data-heir-agent-mark="" className="mt-0.75 flex size-4.5 shrink-0 items-center justify-center overflow-hidden rounded-full bg-heir text-heir-foreground"><Mark aria-hidden className="size-full shrink-0 scale-[1.18]" /></span>
      <p role="status" data-heir-device-receipt="" className="min-w-0 flex-1 rounded-l-sm rounded-r-tile border-l-3 border-heir bg-secondary px-3.5 py-2.5 text-sm leading-details wrap-anywhere text-secondary-foreground">
        {text}
      </p>
    </div>
  );
});
