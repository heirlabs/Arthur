package es.heir.phone.thinapp;

import ai.eliza.plugins.messages.MmsWapPushReceiver;
import ai.eliza.plugins.messages.SmsRoleConfiguration;

/** Standalone {@code ROLE_SMS} MMS WAP push receiver for {@code es.heir.phone.messages}. */
public final class ThinMmsWapPushReceiver extends MmsWapPushReceiver {
    @Override protected SmsRoleConfiguration configuration() {
        return ThinTelephonyConfig.SMS_ROLE;
    }
}
