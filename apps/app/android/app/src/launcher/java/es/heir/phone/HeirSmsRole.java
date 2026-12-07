// spec/app/messages/index.md, "Story: Read a conversation"
package es.heir.phone;

import ai.eliza.plugins.messages.SmsRoleConfiguration;

final class HeirSmsRole {
 private HeirSmsRole() {}
 static final SmsRoleConfiguration CONFIGURATION = new SmsRoleConfiguration(HeirTelephony.CONFIGURATION,
  "heir-messages", "Messages", R.drawable.notification_icon,
  "es.heir.phone.MMS_DOWNLOADED", "es.heir.phone.MMS_RESPONSE_SENT", BuildConfig.APPLICATION_ID + ".mms",
  HeirMmsResultReceiver.class, HeirSmsComposeActivity.class, HeirSmsNoticeActivity.class);
}
