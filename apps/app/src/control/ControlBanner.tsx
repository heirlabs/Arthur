// spec/app/control/overlay.md, "Story: Approve and stop Heir in another app"
import { Banner, Button, StatusDot } from "@repo/ui";
import type { ManagedRuntime } from "effect";
import type { Machine } from "../../gen/app__control__overlay.effect.vibe";
import { useMachine } from "../../gen/app__control__overlay.react.ts";
import { asking, told } from "../../gen/app__control__overlay.ts";
import type { Heir } from "../runtime/ui.tsx";
import { externalControl } from "./control.vibe";

export interface ControlBannerProps {
  /** Provides the overlay's machine, `externalControl` of control.vibe, over the resident agent. */
  readonly runtime: ManagedRuntime.ManagedRuntime<Machine, unknown>;
}

const unsure = new Set(["Refused", "Unknown"]);

/**
 * Compact system-overlay banner: the agent's asking to work in an app, with Approve and Dismiss, and while it holds a
 * lease, what it is doing there with Stop, each offered exactly when the rules allow it.
 * @model spec/app/control/overlay.md
 */
export function ControlBanner({ runtime }: ControlBannerProps) {
  const { state, can, send } = useMachine(runtime);
  if (state === undefined) return null;
  const { shown } = state;
  if (shown.leased || shown.acting) {
    const stopping = state.stopping.outcome === "Recorded" || state.stopping.outcome === "Sent";
    return (
      <Banner
        data-heir-control-banner=""
        variant={unsure.has(state.stopping.outcome) ? "warn" : "info"}
        aria-label="External app control"
        action={can({ type: "halt" }) ? <Button variant="destructive" size="sm" onClick={() => void send({ type: "halt" })}>Stop</Button> : null}
      >
        <div className="flex items-center gap-2">
          <StatusDot status={shown.acting || stopping ? "busy" : "ok"} label={stopping ? "Stopping" : shown.acting ? "Acting" : "Active"} />
          <span className="truncate text-sm font-medium text-foreground">
            {unsure.has(state.stopping.outcome)
              ? "Heir could not confirm it stopped"
              : shown.acting ? `Heir acting in ${shown.app}` : `Heir control active in ${shown.app}`}
          </span>
          <span className="text-xs text-muted-foreground tabular-nums">{`${shown.usedOps}/${shown.maxOps}`}</span>
        </div>
      </Banner>
    );
  }
  const requested = asking(state);
  const refused = told(state);
  if (!requested && !refused) return null;
  const approve = { type: "approve", app: shown.asked, askedAt: shown.askedAt } as const;
  return (
    <Banner
      data-heir-control-lease-request=""
      data-screen-withheld=""
      variant={refused ? "warn" : "info"}
      aria-label="Approve external app control"
      action={
        <div className="flex items-center gap-1.5">
          {can({ type: "dismiss" }) && <Button variant="ghost" size="sm" onClick={() => void send({ type: "dismiss" })}>Dismiss</Button>}
          {can(approve) && <Button variant="primary" size="sm" onClick={() => void send(approve)}>Approve</Button>}
        </div>
      }
    >
      <div className="flex items-center gap-2">
        <StatusDot status="busy" label="Approval requested" />
        <div className="min-w-0 text-sm text-foreground">
          {requested && <p className="break-all font-medium">Allow Heir in {shown.asked}</p>}
          {refused && <p className="break-all">Heir could not start in {state.granting}</p>}
        </div>
      </div>
    </Banner>
  );
}

const controlRuntimes = new WeakMap<Heir, ManagedRuntime.ManagedRuntime<Machine, unknown>>();

function controlRuntimeFor(heir: Heir) {
  const existing = controlRuntimes.get(heir);
  if (existing !== undefined) return existing;
  const created = heir.over(externalControl);
  controlRuntimes.set(heir, created);
  return created;
}

/** Overlay-scoped host that lazily binds the external-app control runtime over `heir` and mounts `ControlBanner`. */
export function OverlayControlBanner({ heir }: { readonly heir: Heir }) {
  return <ControlBanner runtime={controlRuntimeFor(heir)} />;
}
