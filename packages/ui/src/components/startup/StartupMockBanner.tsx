import { Button } from "../Button.tsx";

export type StartupMockBannerProps = {
  /** Leaves mock mode; offered only while mock mode is on. */
  onExit?: () => void;
};

/**
 * Says that what is on screen is simulated, on every surface, with the way out of it.
 * @model spec/app/startup/access.md
 */
export function StartupMockBanner({ onExit }: StartupMockBannerProps) {
  return (
    <div role="status" className="flex min-h-8.5 shrink-0 items-center justify-between gap-2 bg-heir px-2.5 text-xs font-semibold text-heir-foreground">
      <span>Mock mode · simulated data and actions</span>
      {onExit ? <Button variant="ghost" size="sm" className="h-6 border border-heir-foreground px-2.5 text-xs text-heir-foreground before:-inset-x-1 before:-inset-y-2.5 hover:bg-heir-foreground/10 focus-visible:outline-heir-foreground active:bg-heir-foreground/20" onClick={onExit}>Exit mock mode</Button> : null}
    </div>
  );
}
