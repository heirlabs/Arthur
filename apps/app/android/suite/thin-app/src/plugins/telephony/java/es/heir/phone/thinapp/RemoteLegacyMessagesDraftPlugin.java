// spec/app/messages/index.md, "Story: Start a new message"
package es.heir.phone.thinapp;

import es.heir.phone.ipc.HeirIpcContract;
import es.heir.phone.runtime.CorePluginProxy;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = HeirIpcContract.LEGACY_MESSAGES_DRAFT_PLUGIN)
public final class RemoteLegacyMessagesDraftPlugin extends CorePluginProxy {
    @Override protected String corePluginName() {
        return HeirIpcContract.LEGACY_MESSAGES_DRAFT_PLUGIN;
    }

    @PluginMethod public void presence(PluginCall call) {
        forwardToCore(call, HeirIpcContract.LEGACY_MESSAGES_DRAFT_PRESENCE);
    }
}
