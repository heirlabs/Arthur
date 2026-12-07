package es.heir.phone.thinapp;

import ai.eliza.plugins.reminders.ReminderConfiguration;
import ai.eliza.plugins.reminders.ReminderPlugin;
import android.Manifest;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;

/** Thin standalone {@code ElizaReminders} plugin scheduling and tracking durable reminder alarms. */
@CapacitorPlugin(name = "ElizaReminders", permissions = {
    @Permission(alias = "notifications", strings = { Manifest.permission.POST_NOTIFICATIONS })
})
public final class ThinRemindersPlugin extends ReminderPlugin {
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
        ThinReminderReceiver.class,
        ThinAppActivity.class,
        "Ask Arthur"
    );

    public ThinRemindersPlugin() {
        super(CONFIGURATION, KeystoreReminderStore.FACTORY);
    }
}
