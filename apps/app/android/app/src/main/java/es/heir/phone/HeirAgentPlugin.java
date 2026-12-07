// spec/agent/index.md, "Story: Run Heir's agent on the phone"
package es.heir.phone;

import ai.eliza.os.agent.AgentPlugin;
import com.getcapacitor.JSObject;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONException;

/**
 * HeirCore {@code ElizaAgent} plugin routing lifecycle commands and status observations through
 * {@link HeirAgentService} so zero-cloud local mode and Cloud mode share one resident channel.
 */
@CapacitorPlugin(name = "ElizaAgent")
public final class HeirAgentPlugin extends AgentPlugin {
  private AutoCloseable combinedObservation;

  @Override public void load() {
    combinedObservation = HeirAgentService.observe(() -> notifyListeners("status", combinedStatus()));
  }

  @Override @PluginMethod public void getStatus(PluginCall call) {
    call.resolve(combinedStatus());
  }

  @Override @PluginMethod public void start(PluginCall call) {
    runLifecycle(call, () -> HeirAgentService.startAgent(getContext()));
  }

  @Override @PluginMethod public void stop(PluginCall call) {
    runLifecycle(call, () -> HeirAgentService.stopAgent(getContext()));
  }

  @Override @PluginMethod public void restart(PluginCall call) {
    runLifecycle(call, () -> HeirAgentService.restartAgent(getContext()));
  }

  @Override protected void handleOnDestroy() {
    if (combinedObservation != null) {
      try {
        combinedObservation.close();
      } catch (Exception ignored) {
      }
      combinedObservation = null;
    }
    super.handleOnDestroy();
  }

  private JSObject combinedStatus() {
    try {
      return JSObject.fromJSONObject(HeirAgentService.status(getContext()));
    } catch (JSONException impossible) {
      throw new IllegalStateException(impossible);
    }
  }

  private void runLifecycle(PluginCall call, Runnable action) {
    try {
      action.run();
    } catch (IllegalStateException refused) {
      call.reject(refused.getMessage());
      return;
    }
    call.resolve(combinedStatus());
  }
}
