// spec/app/shell/index.md, "Phone and Messages exist only on a Heir image, and Contacts only where that image admits it"
package es.heir.phone;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Prepares role components for the privileged Provision app on a fresh Heir image. */
public final class HeirTelephonySetupReceiver extends BroadcastReceiver {
 private static final String ACTION = "es.heir.phone.action.PREPARE_TELEPHONY_ROLES";

 @Override public void onReceive(Context context, Intent intent) {
  if (!isOrderedBroadcast()) return;
  setResultCode(Activity.RESULT_CANCELED);
  if (intent == null || !ACTION.equals(intent.getAction())) return;
  try {
   if (HeirTelephonyRoles.prepare(context)) setResultCode(Activity.RESULT_OK);
  } catch (RuntimeException unavailable) {
   Log.w("HeirTelephonySetup", "Role component preparation unavailable", unavailable);
  }
 }
}
