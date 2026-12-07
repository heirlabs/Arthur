package es.heir.phone;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.telephony.TelephonyManager;
import com.getcapacitor.JSObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Each Carrier &amp; SIM field answers what Android said of it: its value, or why there is none. A
 * refused permission and an unsupported read are told apart from a value Android does not have.
 * JVM evidence only: no real TelephonyManager, SIM or eSIM is read.
 */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
public class HeirCarrierSetupPluginTest {
    private static Context recordingContext(List<Intent> started, Set<String> missing, Set<String> denied) {
        return new ContextWrapper(RuntimeEnvironment.getApplication()) {
            @Override public void startActivity(Intent intent) {
                String action = intent.getAction();
                if (missing.contains(action)) throw new ActivityNotFoundException(action);
                if (denied.contains(action)) throw new SecurityException(action);
                started.add(intent);
            }
        };
    }

    @Test public void aFieldSaysWhyItHasNoValue() {
        JSObject imei = HeirCarrierSetupPlugin.field(() -> " 356938035643809 ");
        assertEquals("available", imei.getString("status"));
        assertEquals("356938035643809", imei.getString("value"));
        assertEquals("permission-denied", HeirCarrierSetupPlugin.field(() -> { throw new SecurityException("READ_PRIVILEGED_PHONE_STATE"); }).getString("status"));
        assertEquals("unsupported", HeirCarrierSetupPlugin.field(() -> { throw new UnsupportedOperationException(); }).getString("status"));
        assertEquals("unavailable", HeirCarrierSetupPlugin.field(() -> { throw new IllegalStateException(); }).getString("status"));
        assertEquals("unavailable", HeirCarrierSetupPlugin.field(() -> null).getString("status"));
        assertEquals("unavailable", HeirCarrierSetupPlugin.field(() -> "unknown").getString("status"));
        assertFalse(HeirCarrierSetupPlugin.field(() -> "").has("value"));
    }

    @Test public void voicemailSettingsUsesConfigureVoicemailAndFallsBackCleanly() {
        String[] actions = HeirCarrierSetupPlugin.settingsActions("voicemail", 35);
        assertArrayEquals(new String[] {
            TelephonyManager.ACTION_CONFIGURE_VOICEMAIL,
            TelecomManager.ACTION_SHOW_CALL_SETTINGS,
            Settings.ACTION_DATA_ROAMING_SETTINGS,
            Settings.ACTION_WIRELESS_SETTINGS,
            Settings.ACTION_SETTINGS,
        }, actions);
        assertArrayEquals(new String[] { Settings.ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS, Settings.ACTION_SETTINGS }, HeirCarrierSetupPlugin.settingsActions("sim", 35));
        assertArrayEquals(new String[] { Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SETTINGS }, HeirCarrierSetupPlugin.settingsActions("sim", 30));
        assertArrayEquals(new String[] { Settings.ACTION_APN_SETTINGS, Settings.ACTION_SETTINGS }, HeirCarrierSetupPlugin.settingsActions("apn", 35));
        assertNull(HeirCarrierSetupPlugin.settingsActions("unknown", 35));
        assertNull(HeirCarrierSetupPlugin.settingsActions(null, 35));

        List<Intent> direct = new ArrayList<>();
        assertTrue(HeirCarrierSetupPlugin.openCarrierSettings(recordingContext(direct, Set.of(), Set.of()), "voicemail", actions, 35));
        assertEquals(1, direct.size());
        assertEquals(TelephonyManager.ACTION_CONFIGURE_VOICEMAIL, direct.get(0).getAction());
        assertTrue((direct.get(0).getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0);
        assertNull(direct.get(0).getData());
        assertNull(direct.get(0).getExtras());

        List<Intent> callSettings = new ArrayList<>();
        assertFalse(HeirCarrierSetupPlugin.openCarrierSettings(
            recordingContext(callSettings, Set.of(TelephonyManager.ACTION_CONFIGURE_VOICEMAIL), Set.of()),
            "voicemail", actions, 35));
        assertEquals(TelecomManager.ACTION_SHOW_CALL_SETTINGS, callSettings.get(0).getAction());

        List<Intent> mobileNetworks = new ArrayList<>();
        assertFalse(HeirCarrierSetupPlugin.openCarrierSettings(
            recordingContext(mobileNetworks, Set.of(TelephonyManager.ACTION_CONFIGURE_VOICEMAIL), Set.of(TelecomManager.ACTION_SHOW_CALL_SETTINGS)),
            "voicemail", actions, 35));
        assertEquals(Settings.ACTION_DATA_ROAMING_SETTINGS, mobileNetworks.get(0).getAction());

        assertFalse(HeirCarrierSetupPlugin.openCarrierSettings(
            recordingContext(new ArrayList<>(), Set.of(), Set.of()),
            "sim", HeirCarrierSetupPlugin.settingsActions("sim", 30), 30));

        assertThrows(ActivityNotFoundException.class, () -> HeirCarrierSetupPlugin.openCarrierSettings(
            recordingContext(new ArrayList<>(), Set.of(actions), Set.of()),
            "voicemail", actions, 35));
    }
}
