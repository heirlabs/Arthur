// spec/app/telephony/callBar.md, "Story: See my live call over every view"
package es.heir.phone;

final class HeirLauncher {
 private HeirLauncher() {}

 static void register(MainActivity activity, boolean image) {
  HeirTelephonyRoles.sync(activity);
  if (image) {
   activity.registerPlugin(HeirOngoingCallPlugin.class);
   HeirTelephonyDeletions.get(activity).start();
  }
 }
}
