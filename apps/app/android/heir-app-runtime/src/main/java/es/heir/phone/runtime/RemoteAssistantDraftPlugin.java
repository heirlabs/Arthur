package es.heir.phone.runtime;

import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Core-proxied {@code HeirAssistantDraft} plugin delegating cross-app assistant draft persistence to HeirCore. */
@CapacitorPlugin(name = "HeirAssistantDraft")
public final class RemoteAssistantDraftPlugin extends CorePluginProxy {
    @Override protected String corePluginName() { return "HeirAssistantDraft"; }

    @PluginMethod public void read(PluginCall call) { forwardToCore(call, "read"); }
    @PluginMethod public void exchange(PluginCall call) { forwardToCore(call, "exchange"); }
}
