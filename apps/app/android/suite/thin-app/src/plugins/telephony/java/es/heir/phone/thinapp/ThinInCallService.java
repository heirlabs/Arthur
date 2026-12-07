package es.heir.phone.thinapp;

import ai.eliza.plugins.phone.TelecomCallConfiguration;
import ai.eliza.plugins.phone.TelecomCallService;

/** Standalone {@code ROLE_DIALER} {@link TelecomCallService} for {@code es.heir.phone.phone}. */
public final class ThinInCallService extends TelecomCallService {
    @Override protected TelecomCallConfiguration configuration() {
        return ThinTelephonyConfig.CALL_CONFIG;
    }
}
