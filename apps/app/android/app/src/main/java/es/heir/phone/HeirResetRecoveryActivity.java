// spec/app/settings/reset.md
package es.heir.phone;

import ai.eliza.plugins.system.reset.DataReset;
import ai.eliza.plugins.system.reset.DataResetRecoveryActivity;

public final class HeirResetRecoveryActivity extends DataResetRecoveryActivity {
 @Override protected DataReset reset() { return HeirResetPlugin.RESET; }
}
