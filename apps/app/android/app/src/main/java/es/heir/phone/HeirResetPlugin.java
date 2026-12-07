// spec/app/settings/reset.md
package es.heir.phone;

import ai.eliza.plugins.system.reset.DataReset;
import ai.eliza.plugins.system.reset.DataResetPlugin;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "ElizaReset")
public final class HeirResetPlugin extends DataResetPlugin {
 static final DataReset RESET = DataReset.builder("reset-heir", HeirResetRecoveryActivity.class)
  .recoveryProcessSuffix(":reset_recovery").logTag("HeirReset").build();

 @Override protected DataReset reset() { return RESET; }
}
