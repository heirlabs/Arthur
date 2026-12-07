// spec/app/telephony/messages.md
package es.heir.phone;

import ai.eliza.plugins.messages.MmsWapPushReceiver;
import ai.eliza.plugins.messages.SmsRoleConfiguration;

public final class HeirMmsWapPushReceiver extends MmsWapPushReceiver {
 @Override protected SmsRoleConfiguration configuration() { return HeirSmsRole.CONFIGURATION; }
}
