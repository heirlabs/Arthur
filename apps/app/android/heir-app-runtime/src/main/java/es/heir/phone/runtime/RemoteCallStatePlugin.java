package es.heir.phone.runtime;

import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Core-proxied {@code HeirCallState} plugin delegating live telecom call state snapshots to HeirCore. */
@CapacitorPlugin(name = "HeirCallState")
public final class RemoteCallStatePlugin extends CorePluginProxy {
    @Override protected String corePluginName() { return "HeirCallState"; }

    @PluginMethod public void callState(PluginCall call) { forwardToCore(call, "callState"); }
}
