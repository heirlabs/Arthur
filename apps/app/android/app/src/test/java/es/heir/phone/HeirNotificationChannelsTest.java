// spec/app/notices/index.md
package es.heir.phone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationChannelGroup;
import android.app.NotificationManager;
import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Verifies eliza-agent status channel defaults, Android 13+ blockability, and non-agent channel isolation. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
public class HeirNotificationChannelsTest {
 @Test public void freshAgentStatusChannelIsQuietBlockableAndSecretOnLockscreen() {
  NotificationChannel raw = new NotificationChannel(
   HeirNotificationChannels.AGENT_STATUS_CHANNEL,
   "Heir assistant",
   NotificationManager.IMPORTANCE_LOW
  );
  NotificationChannel configured = HeirNotificationChannels.configureAgentStatusChannel(raw);
  assertEquals(NotificationManager.IMPORTANCE_MIN, configured.getImportance());
  assertFalse(configured.canShowBadge());
  assertEquals(Notification.VISIBILITY_SECRET, configured.getLockscreenVisibility());
  assertTrue(configured.isBlockable());
 }

 @Test public void normalizedChannelUnlocksExistingAgentStatusChannelAndBecomesIdempotent() {
  Context context = RuntimeEnvironment.getApplication();
  HeirNotificationChannels.Row agentRow = HeirNotificationChannels.ROWS[0];

  NotificationChannel lockedLow = new NotificationChannel(
   HeirNotificationChannels.AGENT_STATUS_CHANNEL,
   "Heir assistant",
   NotificationManager.IMPORTANCE_LOW
  );
  lockedLow.setBlockable(false);
  lockedLow.setGroup(HeirNotificationChannels.ASSISTANT);

  NotificationChannel upgraded = HeirNotificationChannels.normalizedChannel(context, agentRow, lockedLow);
  assertNotNull(upgraded);
  assertEquals("Heir assistant", upgraded.getName().toString());
  assertEquals(HeirNotificationChannels.ASSISTANT, upgraded.getGroup());
  assertEquals(NotificationManager.IMPORTANCE_MIN, upgraded.getImportance());
  assertFalse(upgraded.canShowBadge());
  assertEquals(Notification.VISIBILITY_SECRET, upgraded.getLockscreenVisibility());
  assertTrue(upgraded.isBlockable());

  assertNull(HeirNotificationChannels.normalizedChannel(context, agentRow, upgraded));

  NotificationChannel lockedMuted = new NotificationChannel(
   HeirNotificationChannels.AGENT_STATUS_CHANNEL,
   "Heir assistant",
   NotificationManager.IMPORTANCE_NONE
  );
  lockedMuted.setBlockable(false);
  lockedMuted.setGroup(HeirNotificationChannels.ASSISTANT);

  NotificationChannel unlockedMuted = HeirNotificationChannels.normalizedChannel(context, agentRow, lockedMuted);
  assertNotNull(unlockedMuted);
  assertEquals(NotificationManager.IMPORTANCE_NONE, unlockedMuted.getImportance());
  assertTrue(unlockedMuted.isBlockable());
  assertFalse(unlockedMuted.canShowBadge());
 }

 @Test public void describeDowngradesExistingAgentStatusChannelWithoutTouchingAlerts() {
  Context context = RuntimeEnvironment.getApplication();
  NotificationManager manager = context.getSystemService(NotificationManager.class);
  assertNotNull(manager);

  manager.createNotificationChannelGroup(new NotificationChannelGroup(HeirNotificationChannels.ASSISTANT, "Assistant"));
  NotificationChannel existingAgent = new NotificationChannel(
   HeirNotificationChannels.AGENT_STATUS_CHANNEL,
   "Heir assistant",
   NotificationManager.IMPORTANCE_LOW
  );
  existingAgent.setBlockable(false);
  existingAgent.setGroup(HeirNotificationChannels.ASSISTANT);
  manager.createNotificationChannel(existingAgent);

  NotificationChannel alerts = new NotificationChannel(
   "eliza-agent-alerts",
   "Heir alerts",
   NotificationManager.IMPORTANCE_LOW
  );
  alerts.setShowBadge(true);
  alerts.setBlockable(false);
  manager.createNotificationChannel(alerts);

  HeirNotificationChannels.describe(context);

  NotificationChannel updatedAgent = manager.getNotificationChannel(HeirNotificationChannels.AGENT_STATUS_CHANNEL);
  assertNotNull(updatedAgent);
  assertEquals("Heir assistant", updatedAgent.getName().toString());
  assertEquals(HeirNotificationChannels.ASSISTANT, updatedAgent.getGroup());
  assertEquals(NotificationManager.IMPORTANCE_MIN, updatedAgent.getImportance());

  NotificationChannel untouchedAlerts = manager.getNotificationChannel("eliza-agent-alerts");
  assertNotNull(untouchedAlerts);
  assertEquals(NotificationManager.IMPORTANCE_LOW, untouchedAlerts.getImportance());
  assertTrue(untouchedAlerts.canShowBadge());
  assertFalse(untouchedAlerts.isBlockable());
 }

 @Test public void describeNeverRaisesOwnerMutedAgentStatusChannel() {
  Context context = RuntimeEnvironment.getApplication();
  NotificationManager manager = context.getSystemService(NotificationManager.class);
  assertNotNull(manager);

  manager.createNotificationChannelGroup(new NotificationChannelGroup(HeirNotificationChannels.ASSISTANT, "Assistant"));
  NotificationChannel muted = new NotificationChannel(
   HeirNotificationChannels.AGENT_STATUS_CHANNEL,
   "Heir assistant",
   NotificationManager.IMPORTANCE_NONE
  );
  muted.setBlockable(false);
  muted.setGroup(HeirNotificationChannels.ASSISTANT);
  manager.createNotificationChannel(muted);

  HeirNotificationChannels.describe(context);

  NotificationChannel updated = manager.getNotificationChannel(HeirNotificationChannels.AGENT_STATUS_CHANNEL);
  assertNotNull(updated);
  assertEquals(NotificationManager.IMPORTANCE_NONE, updated.getImportance());
 }

 @Test public void statusNotificationIsQuietLocalServiceCategoryWithoutDroppingContent() {
  Context context = RuntimeEnvironment.getApplication();
  Notification base = new Notification.Builder(context, HeirNotificationChannels.AGENT_STATUS_CHANNEL)
   .setSmallIcon(android.R.drawable.ic_dialog_info)
   .setContentTitle("Heir")
   .setContentText("Heir is running on this phone.")
   .setOngoing(true)
   .build();

  Notification quiet = HeirNotificationChannels.configureAgentStatusNotification(context, base);
  assertEquals(HeirNotificationChannels.AGENT_STATUS_CHANNEL, quiet.getChannelId());
  assertEquals(Notification.CATEGORY_SERVICE, quiet.category);
  assertEquals(Notification.VISIBILITY_SECRET, quiet.visibility);
  assertTrue((quiet.flags & Notification.FLAG_LOCAL_ONLY) != 0);
  assertTrue((quiet.flags & Notification.FLAG_ONGOING_EVENT) != 0);
  assertEquals("Heir", quiet.extras.getString(Notification.EXTRA_TITLE));
  assertEquals("Heir is running on this phone.", quiet.extras.getString(Notification.EXTRA_TEXT));
 }
}
