// spec/app/account/billing.md, "Coming back from the browser, giving up on it, or waiting too long for it, confirms a checkout of this sign-in with Cloud and checks the plan; the return itself changes nothing"
package es.heir.phone;

import es.heir.phone.ipc.HeirIpcContract;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * Translucent, no-history trampoline receiving {@code https://placeholder.heir.es/heiros/billing/return},
 * capturing the verified Stripe return state, broadcasting it across HeirCore and thin apps,
 * and returning focus to whichever Heir app initiated checkout without spawning the monolith launcher.
 */
public final class HeirBillingReturnActivity extends Activity {
    private static final String SETTINGS_PACKAGE = "es.heir.phone.settings";

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean captured = BillingReturn.capture(getIntent());
        if (captured) {
            MainActivity.notifyBillingReturn();
            String callerPkg = BillingReturn.consumeCheckoutCaller();
            boolean callerTrusted = callerPkg != null && HeirIpcContract.hasCoreSignature(this, callerPkg);
            boolean settingsInstalled = HeirIpcContract.hasCoreSignature(this, SETTINGS_PACKAGE);
            String target = resolveReturnPackage(
                callerPkg,
                callerTrusted,
                MainActivity.isLive(),
                settingsInstalled,
                getPackageName()
            );
            if (target != null && !target.isBlank()) {
                bringPackageToFront(this, target);
            }
        }
        finish();
        overridePendingTransition(0, 0);
    }

    static String resolveReturnPackage(
        String callerPkg,
        boolean callerTrusted,
        boolean mainLive,
        boolean settingsInstalled,
        String corePackage
    ) {
        if (callerPkg != null && !HeirIpcContract.CORE_PACKAGE.equals(callerPkg) && callerTrusted) {
            return callerPkg;
        }
        if (mainLive) {
            return corePackage;
        }
        if (settingsInstalled) {
            return SETTINGS_PACKAGE;
        }
        return corePackage;
    }

    static void bringPackageToFront(Activity from, String packageName) {
        try {
            Intent launch = from.getPackageManager().getLaunchIntentForPackage(packageName);
            if (launch == null) {
                launch = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(packageName);
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            from.startActivity(launch);
        } catch (RuntimeException ignored) {
        }
    }
}
