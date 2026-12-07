// spec/app/reminders/alerts.md, "Story: Alert on due reminders and act from the banner"; spec/app/platform/index.md, "Story: Reach the phone's native capabilities"
package es.heir.phone;

import ai.eliza.plugins.reminders.ReminderConfiguration;
import ai.eliza.plugins.reminders.ReminderPlugin;
import ai.eliza.plugins.reminders.SecureStringStore;
import android.Manifest;
import android.content.Context;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;

/** Monolith {@code ElizaReminders} plugin scheduling and tracking durable reminder alarms. */
@CapacitorPlugin(name = "ElizaReminders", permissions = {
 @Permission(alias = "notifications", strings = { Manifest.permission.POST_NOTIFICATIONS })
})
public final class HeirRemindersPlugin extends ReminderPlugin {
 static final ReminderConfiguration CONFIGURATION = new ReminderConfiguration(
  "heir-reminders-envelope",
  "heir-reminders-legacy",
  "heir-reminder-taps:v1",
  "heir_reminders",
  "Reminders",
  "Scheduled Heir reminders",
  "Reminder",
  "es.heir.phone.reminders.REMIND",
  "es.heir.phone.reminders.DECISION",
  "es.heir.phone.reminders.OPEN",
  "heir-reminder-alarm:",
  "heir-reminder-decision:",
  "heir-reminder-tap:",
  "reminderId",
  "occurrenceId",
  "decision",
  "heir-reminder:",
  HeirReminderReceiver.class,
  MainActivity.class,
  "Ask Arthur",
  R.drawable.notification_icon
 );

 static final SecureStringStore.Factory STORAGE = HeirRemindersPlugin::secureStore;

 private static SecureStringStore secureStore(Context context) {
  HeirSecureSlots slots = HeirSecureSlots.of(context);
  return new SecureStringStore() {
   @Override public String identity() { return "heir-secure-slots:reminders"; }
   @Override public String read(String key) throws Exception { return slots.read(key); }
   @Override public void write(String key, String value) throws Exception { slots.write(key, value); }
  };
 }

 public HeirRemindersPlugin() {
  super(CONFIGURATION, STORAGE);
 }
}
