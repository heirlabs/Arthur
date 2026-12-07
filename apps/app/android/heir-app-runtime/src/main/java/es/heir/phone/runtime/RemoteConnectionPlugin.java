package es.heir.phone.runtime;

import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Core-proxied {@code HeirConnection} Capacitor plugin delegating secure connection custody to HeirCore. */
@CapacitorPlugin(name = "HeirConnection")
public final class RemoteConnectionPlugin extends CorePluginProxy {
    @Override protected String corePluginName() { return "HeirConnection"; }

    @PluginMethod public void secureRead(PluginCall call) { forwardToCore(call, "secureRead"); }
    @PluginMethod public void secureCompareExchange(PluginCall call) { forwardToCore(call, "secureCompareExchange"); }
}
