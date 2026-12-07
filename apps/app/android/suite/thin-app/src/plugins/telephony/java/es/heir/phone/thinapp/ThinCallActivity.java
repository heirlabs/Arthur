package es.heir.phone.thinapp;

import ai.eliza.plugins.phone.TelecomCallActivity;

/** Standalone native Telecom call screen for {@code es.heir.phone.phone}. */
public final class ThinCallActivity extends TelecomCallActivity {
    @Override protected String title() {
        return "HEIR";
    }
}
