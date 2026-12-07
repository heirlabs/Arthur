// spec/app/telephony/messages.md
package es.heir.phone;

import ai.eliza.plugins.messages.MmsResultReceiver;
import ai.eliza.plugins.messages.SmsRoleConfiguration;

public final class HeirMmsResultReceiver extends MmsResultReceiver {
 @Override protected SmsRoleConfiguration configuration() { return HeirSmsRole.CONFIGURATION; }
}
