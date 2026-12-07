// spec/app/shell/index.md, "Story: Move between Home and the apps"; spec/app/shell/index.md, "On the launcher the first page of Settings and of Workflows draws no Back, and Android's Back still leaves it"
import { Button, cn } from "@repo/ui";
import { ChevronLeft } from "lucide-react";
import { type ReactNode, type Ref, createContext, use } from "react";
import { type AppPage, type Shell, drawsAppBack } from "../../gen/app__shell.ts";
import { useMachineSelector as useShellSelector } from "../../gen/app__shell.react.ts";
import type { Canvas } from "../../gen/app__shell__keyboard.ts";
import { useMachineSelector as useCanvasSelector } from "../../gen/app__shell__keyboard.react.ts";
import type { Heir } from "../runtime/ui.tsx";
import { type HeirSurface, currentSurface } from "../surface.ts";

const SurfaceContext = createContext<HeirSurface | undefined>(undefined);

/** Provides the resolved active `HeirSurface` to descendant views and shell back controls. */
export function SurfaceProvider({ surface, children }: { surface: HeirSurface; children: ReactNode }) {
  return <SurfaceContext value={surface}>{children}</SurfaceContext>;
}

/** Whether the active surface is a standalone single-view app (`surface=app`). */
export function useStandaloneAppSurface(): boolean {
  return (use(SurfaceContext) ?? currentSurface()).mode === "app";
}

const launcherOf = (canvas: Canvas | undefined) => canvas?.launcher ?? false;

const drawsOn = (launcher: boolean, page: AppPage) => (shell: Shell | undefined) => shell !== undefined && drawsAppBack(shell, launcher, page);

/** Whether Back is drawn, by whether Heir is the launcher and which page asks: one selector each, so a header redraws only when its answer changes. */
const drawsBack: Readonly<Record<"launcher" | "app", Readonly<Record<AppPage, (shell: Shell | undefined) => boolean>>>> = {
  launcher: { FirstPage: drawsOn(true, "FirstPage"), InnerPage: drawsOn(true, "InnerPage") },
  app: { FirstPage: drawsOn(false, "FirstPage"), InnerPage: drawsOn(false, "InnerPage") },
};

function useBack(heir: Heir, page: AppPage): boolean {
  const launcher = useCanvasSelector(heir.runtime, launcherOf);
  return useShellSelector(heir.runtime, drawsBack[launcher ? "launcher" : "app"][page]);
}

/** Whether an app's first page draws its Back: never while Heir is the launcher (`drawsAppBack`, FirstPage) or in a standalone thin app (`surface=app`). */
export function useFirstPageBack(heir: Heir): boolean {
  const standalone = useStandaloneAppSurface();
  const draws = useBack(heir, "FirstPage");
  return !standalone && draws;
}

/**
 * The shell's Back control placed inside an area's own header; `className` sizes it to that header. Marked as an app's
 * `firstPage`, it is not drawn while Heir is the launcher or in a standalone thin app (`surface=app`); Android's Back
 * still leaves. `standaloneHide` hides a root Back control only in standalone `surface=app` mode without changing
 * unified launcher mode. `label` names it, "Back" unless the app's own header names it otherwise. `thinDestination`
 * names the next screen of an in-app Back.
 */
export function AppBack({ heir, className, firstPage = false, standaloneHide = false, label = "Back", thinDestination, ref }: {
  heir: Heir;
  className?: string;
  firstPage?: boolean;
  standaloneHide?: boolean;
  label?: string;
  thinDestination?: string;
  ref?: Ref<HTMLButtonElement>;
}) {
  const standalone = useStandaloneAppSurface();
  const draws = useBack(heir, firstPage ? "FirstPage" : "InnerPage");
  if (!draws || (standalone && (firstPage || standaloneHide))) return null;
  return <Button variant="ghost" size="icon" aria-label={label} data-heir-thin-control={thinDestination} ref={ref} className={cn("rounded-lg", className)} onClick={() => void heir.back()}><ChevronLeft /></Button>;
}
