import type { ReactNode, RefCallback } from "react";
import { ChevronLeft } from "lucide-react";
import { cn } from "../../lib/cn.ts";
import { Button } from "../Button.tsx";
import { Screen } from "../Screen.tsx";
import { SettingsAndroidNotice } from "./SettingsAndroidNotice.tsx";
import type { AndroidTold } from "./vocabulary.ts";

export type SettingsPageProps = {
  /** The page's one title. */
  title: string;
  /** The top-level Settings page has the full-size title and the shell's Back control. */
  top?: boolean;
  /** Kind of navigation the owner reached before opening Settings. */
  leading?: ReactNode;
  /** Goes back to the parent page, at the row left; the Back button is shown only with it, so the first page has none. */
  onBack?: () => void;
  /** The parent page Back returns to. */
  backLabel?: string;
  /** The standalone screen scope Back returns to. */
  backLayer?: string;
  /** Binds the mounted Back button to the owning page's destination. */
  backRef?: RefCallback<HTMLButtonElement>;
  /** The scope of this page when the installed app describes its screen. */
  thinLayer?: string;
  /** The page has rendered the settled state its navigation reports. */
  settled?: boolean;
  /** What Heir tells about the last start of an Android page, above the rows. */
  told?: AndroidTold;
  /** The page's own actions, at the end of its header. */
  actions?: ReactNode;
  /** The page's rows. */
  children?: ReactNode;
};

/**
 * Gives the Back control focus as the page appears, when focus is nowhere or was left on a page now covered: a page
 * opened from a row leaves that row focused, and inert, under it.
 */
const focusOnEntry = (back: HTMLButtonElement | null) => {
  const focused = document.activeElement;
  if (back && (focused === null || focused === document.body || focused.closest("[inert]") !== null)) back.focus();
};

const pageBase = [
  "[&>main]:touch-pan-y [&>main]:pb-[calc(--spacing(6)+max(--spacing(28.5),var(--heir-dock-overlap,5.75rem),var(--heir-safe-bottom,env(safe-area-inset-bottom,0px))))] [&>main]:scroll-pb-[calc(--spacing(6)+max(--spacing(28.5),var(--heir-dock-overlap,5.75rem),var(--heir-safe-bottom,env(safe-area-inset-bottom,0px))))] not-in-data-[heir-title-row]:not-in-data-[heir-launcher]:[&>header>h1]:truncate",
  "in-data-[heir-launcher]:pt-[max(--spacing(11),var(--heir-safe-top))] in-data-[heir-launcher]:[&>header]:min-h-14",
];
const pages = {
  top: cn(pageBase, "in-data-[heir-launcher]:[&>header]:pl-5 in-data-[heir-launcher]:[&>header>h1]:pl-0"),
  below: cn(pageBase, "in-data-[heir-launcher]:[&>header]:gap-2.5 in-data-[heir-launcher]:[&>header]:pr-4"),
};

/**
 * The frame of every Settings page: its title, the way back and the notice about Android, over a scrolling body. A page
 * opened from a row gives focus to its Back control.
 * @model spec/app/settings/index.md
 */
export function SettingsPage({ title, top = false, leading, onBack, backLabel = "Back", backLayer, backRef, thinLayer, settled, told, actions, children }: SettingsPageProps) {
  const depth = top ? "top" : "below";
  const bindBack: RefCallback<HTMLButtonElement> = backRef ? (element) => {
    focusOnEntry(element);
    return backRef(element);
  } : focusOnEntry;
  return (
    <Screen
      data-settings-page={title}
      data-heir-thin-layer={thinLayer}
      data-settings-settled={settled ? "" : undefined}
      title={title}
      detail={!top}
      leading={leading ?? (onBack ? <Button ref={bindBack} variant="ghost" size="icon" aria-label={backLabel} data-heir-thin-control={backLayer} className="rounded-tile in-data-[heir-launcher]:size-11! in-data-[heir-launcher]:min-w-11! in-data-[heir-launcher]:rounded-full" onClick={onBack}><ChevronLeft aria-hidden /></Button> : undefined)}
      actions={actions}
      className={pages[depth]}
    >
      {told ? <SettingsAndroidNotice told={told} /> : null}
      {children}
    </Screen>
  );
}
