// spec/app/reminders/alerts.md, "Story: Alert on due reminders and act from the banner"; spec/app/platform/index.md, "Story: Reach the phone's native capabilities"
package es.heir.phone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import ai.eliza.plugins.reminders.ReminderPlugin;
import ai.eliza.plugins.reminders.ReminderReceiver;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Verifies the monolith ElizaReminders plugin name, configuration, and broadcast receiver wiring. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
public final class HeirRemindersPluginTest {
 @Test public void monolithRemindersPluginExposesElizaRemindersBridge() {
  CapacitorPlugin annotation = HeirRemindersPlugin.class.getAnnotation(CapacitorPlugin.class);
  assertNotNull(annotation);
  assertEquals("ElizaReminders", annotation.name());
  assertTrue(ReminderPlugin.class.isAssignableFrom(HeirRemindersPlugin.class));
  assertTrue(ReminderReceiver.class.isAssignableFrom(HeirReminderReceiver.class));
  assertEquals(HeirReminderReceiver.class, HeirRemindersPlugin.CONFIGURATION.receiverClass);
  assertEquals(MainActivity.class, HeirRemindersPlugin.CONFIGURATION.activityClass);
  assertEquals("heir_reminders", HeirRemindersPlugin.CONFIGURATION.channelId);
  assertNotNull(new HeirRemindersPlugin());
 }
}
