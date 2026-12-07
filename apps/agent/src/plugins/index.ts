// spec/agent/index.md, "Story: Run Heir's agent on the phone"
import type { AgentPlugin, ModuleContext, ModuleFactory } from "@elizaos/agent-host";
import { Effect } from "effect";
import { DestructiveActionGate } from "./ask-first.ts";
import { clockActions, clockProvider, clockRoutes } from "./clock.ts";
import { HeirControlCoordinator, controlActions, controlProvider, controlRoutes } from "./control.ts";
import { type CloudAccount, importLegacyStoreForRuntime, type LegacyStoreOpener, parseEarlierOwner } from "./legacy-import.ts";
import { HeirLocalLlmController, localLlmRoutes, registerLocalLlmModels } from "./local-llm.ts";
import { HeirMemoryGraphCoordinator, memoryGraphActions, memoryGraphProvider, memoryGraphRoutes } from "./memory-graph.ts";
import { decidePendingReviewAction, pendingReviewsProvider } from "./pending-reviews.ts";
import { remindersAction, remindersProvider, remindersRoutes } from "./reminders.ts";
import { HeirAppsStore } from "./store.ts";
import type { AgentRuntimeLike } from "./types.ts";

/** Product plugin name registered with eliza's resident agent. */
export const heirAppsPluginName = "heir-apps";

/** Build the Heir product plugin backed by `store` (or a new store in `stateDirectory`). */
export function createHeirAppsPlugin(options: {
  readonly stateDirectory?: string;
  readonly timeZone?: string;
  readonly runtime?: AgentRuntimeLike;
  readonly store?: HeirAppsStore;
  readonly control?: HeirControlCoordinator;
  readonly localLlm?: HeirLocalLlmController;
  readonly memoryGraph?: HeirMemoryGraphCoordinator;
  readonly launchBackend?: string;
  readonly environment?: Readonly<Record<string, string>>;
  readonly controlWaitTimeoutMs?: number;
  readonly earlierImport?: {
    readonly legacyStoreDir?: string;
    readonly owner?: CloudAccount;
    readonly account?: CloudAccount;
    readonly conversationWorldId?: string;
    readonly openLegacyStore?: LegacyStoreOpener;
  };
} = {}): {
  readonly plugin: AgentPlugin;
  readonly store: HeirAppsStore;
  readonly control: HeirControlCoordinator;
  readonly localLlm: HeirLocalLlmController;
  readonly memoryGraph: HeirMemoryGraphCoordinator;
} {
  const store = options.store ?? new HeirAppsStore({ stateDirectory: options.stateDirectory });
  const control = options.control ?? new HeirControlCoordinator();
  const memoryGraph = options.memoryGraph ?? new HeirMemoryGraphCoordinator();
  const localLlm = options.localLlm ?? new HeirLocalLlmController({
    stateDirectory: options.stateDirectory,
    launchBackend: options.launchBackend,
    environment: options.environment,
  });
  const timeZone = options.timeZone ?? "UTC";
  const askFirst = new DestructiveActionGate();
  const plugin: AgentPlugin = {
    name: heirAppsPluginName,
    description: "Heir first-party Clock, Reminders, Local LLM, Memory Graph, Safari Co-Pilot, and bounded Device Control actions, providers, and HTTP routes.",
    init: async (_config, runtime) => {
      registerLocalLlmModels(runtime, localLlm);
      const contexts = (runtime as { contexts?: { tryRegister?: (ctx: unknown) => void } } | undefined)?.contexts;
      contexts?.tryRegister?.({
        id: "clock",
        label: "Clock",
        description: "Alarms, countdown timers, the stopwatch, and world clock.",
        descriptionCompressed: "Alarms, timers, stopwatch, and world clock.",
        sensitivity: "personal",
        cacheScope: "agent",
      });
      if (options.earlierImport?.openLegacyStore !== undefined) {
        await importLegacyStoreForRuntime({
          legacyStoreDir: options.earlierImport.legacyStoreDir,
          owner: options.earlierImport.owner,
          account: options.earlierImport.account,
          stateDirectory: options.stateDirectory,
          runtime,
          conversationWorldId: options.earlierImport.conversationWorldId,
          openLegacyStore: options.earlierImport.openLegacyStore,
        });
      }
    },
    actions: [
      ...clockActions(store, timeZone, askFirst),
      remindersAction(store, timeZone, askFirst),
      ...controlActions(control, () => Date.now(), options.controlWaitTimeoutMs),
      ...memoryGraphActions(memoryGraph),
      decidePendingReviewAction(),
    ],
    providers: [
      clockProvider(store, timeZone),
      remindersProvider(store, timeZone),
      controlProvider(control),
      memoryGraphProvider(memoryGraph),
      pendingReviewsProvider(),
    ],
    routes: [
      ...clockRoutes(store, timeZone),
      ...remindersRoutes(store, options.runtime, timeZone),
      ...controlRoutes(control),
      ...localLlmRoutes(localLlm),
      ...memoryGraphRoutes(memoryGraph),
    ],
  };
  return { plugin, store, control, localLlm, memoryGraph };
}

/**
 * Hosted module factory builder for `runAgentCli`'s `hostModules`, binding the Heir product plugin
 * to the agent's state directory and timezone, and the earlier store the phone passes to the account
 * the launch names, so it is brought in only for its owner.
 * @public
 */
export function heirAppsModuleWith(options: { readonly openLegacyStore?: LegacyStoreOpener } = {}): ModuleFactory<never> {
  return (context: ModuleContext) => {
    const environment = context.launch.environment;
    const launch = context.launch as { readonly model?: { readonly backend?: string } } | undefined;
    const { plugin } = createHeirAppsPlugin({
      stateDirectory: context.stateDirectory,
      timeZone: context.timeZone,
      runtime: context.runtime,
      launchBackend: launch?.model?.backend,
      environment,
      earlierImport: {
        legacyStoreDir: environment?.HEIR_LEGACY_STORE_DIR,
        owner: parseEarlierOwner(environment?.HEIR_LEGACY_OWNER),
        account: context.launch.account,
        conversationWorldId: context.conversationOwner?.world,
        openLegacyStore: options.openLegacyStore,
      },
    });
    return Effect.succeed({ name: heirAppsPluginName, plugin });
  };
}

/**
 * Hosted module factory for `runAgentCli`'s `hostModules`, binding the Heir product plugin to the agent's state directory and timezone.
 * @public
 */
export const heirAppsModule: ModuleFactory<never> = heirAppsModuleWith();

export { HeirAppsStore } from "./store.ts";
export {
  HeirControlCoordinator, CONTROL_ACTION_NAME, MAX_LEASE_OPS, isBlockedTarget, parseControlOp,
} from "./control.ts";
export { HeirLocalLlmController } from "./local-llm.ts";
export {
  HeirMemoryGraphCoordinator,
  MEMORY_GRAPH_ACTION_NAME,
  SAFARI_COPILOT_ACTION_NAME,
  isSensitiveSafariDomain,
} from "./memory-graph.ts";
/** @public main.vibe imports it by name in the generated host entry. */
export { makeNativeNotesCleanup } from "./notes-cleanup.vibe";

/** @public Used by the generated host entry with the local inference engine. */
export { notesTranscriptionRoutes } from "./notes-transcription.ts";

/** @public Configures the bundled Inbox read for Heir's phone. */
export { withInboxReads } from "./inbox.vibe";

/** @public Used by the generated host entry with the resident Slack module. */
export { withSlackActions } from "./slack.vibe";

/** @public Used by the generated host entry to gate NOTES_DELETE when Ask before Heir acts is on. */
export { DestructiveActionGate, askBeforeActingOf, withNotesAskFirst } from "./ask-first.ts";
