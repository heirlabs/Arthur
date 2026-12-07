// spec/app/settings/preferences.md, "The size shown is the one the phone says it applied; when it cannot say, Heir says so and reads the size again"
package es.heir.phone.ipc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import es.heir.phone.ipc.HeirIpcContract;
import android.app.Application;
import android.content.Context;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
public final class HeirPreferencesProviderTest {
    @Test public void anOlderLauncherChoiceSurvivesAnUpgradeWithoutRestoringAReplacedOrRemovedChoice() {
        Application app = RuntimeEnvironment.getApplication();
        String mode = HeirIpcContract.KEY_AI_MODE;
        String model = HeirIpcContract.KEY_LOCAL_MODEL;
        String llm = HeirIpcContract.KEY_LLM_MODE;
        String selected = "gemma-4-e2b-it-q4";
        assertFalse(HeirPreferencesProvider.importLauncherPreference(app, mode, "unrecognized"));
        assertFalse(HeirPreferencesProvider.importLauncherPreference(app, model, " " + selected));
        assertFalse(HeirPreferencesProvider.importLauncherPreference(app, HeirIpcContract.KEY_TEXT_SCALE, "120"));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, model, selected));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, mode, "local"));
        assertEquals(selected, HeirPreferencesProvider.readForCore(app, model));
        assertEquals("local", HeirPreferencesProvider.readForCore(app, mode));
        assertTrue(HeirPreferencesProvider.writeForCore(app, mode, "cloud"));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, mode, "local"));
        assertEquals("cloud", HeirPreferencesProvider.readForCore(app, mode));
        assertTrue(HeirPreferencesProvider.removeForCore(app, mode));
        assertTrue(HeirPreferencesProvider.removeForCore(app, model));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, mode, "local"));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, model, selected));
        assertNull(HeirPreferencesProvider.readForCore(app, mode));
        assertNull(HeirPreferencesProvider.readForCore(app, model));

        var nativeStore = app.getSharedPreferences("heir-shared-preferences", Context.MODE_PRIVATE);
        assertTrue(nativeStore.edit().clear().putString(llm, "own-key").commit());
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, mode, "local"));
        assertNull(HeirPreferencesProvider.readForCore(app, mode));
        assertEquals("own-key", HeirPreferencesProvider.readForCore(app, llm));
        assertTrue(HeirPreferencesProvider.removeForCore(app, llm));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, mode, "local"));
        assertNull(HeirPreferencesProvider.readForCore(app, mode));
    }

    @Test public void keepsTheExistingInstallIdentityAndSettingsOrAdoptsTheLaunchersWhenAbsent() {
        Application app = RuntimeEnvironment.getApplication();
        String install = HeirIpcContract.KEY_INSTALL;
        String original = "d956c309-223b-4532-bd4f-ddcadbceea6b";
        String established = "fe7dfd05-c928-4ef3-9278-f9fa15d7c302";
        String choices = HeirIpcContract.KEY_PREFERENCES;
        String optedOut = "{\"askFirst\":true,\"images\":false,\"shares\":[]}";
        assertFalse(HeirPreferencesProvider.importLauncherPreference(app, install, "invalid"));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, install, original));
        assertEquals(original, HeirPreferencesProvider.readForCore(app, install));
        assertTrue(HeirPreferencesProvider.writeForCore(app, install, established));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, install, original));
        assertEquals(established, HeirPreferencesProvider.readForCore(app, install));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, choices, optedOut));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, choices, "{}"));
        assertEquals(optedOut, HeirPreferencesProvider.readForCore(app, choices));
        assertTrue(HeirPreferencesProvider.removeForCore(app, choices));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, choices, optedOut));
        assertNull(HeirPreferencesProvider.readForCore(app, choices));
    }

    @Test public void adoptsOnlyALauncherTextSizeAndKeepsTheNativeZoomAndOwnerChoices() {
        Application app = RuntimeEnvironment.getApplication();
        String key = HeirIpcContract.KEY_TEXT_SCALE;
        var shared = app.getSharedPreferences("heir-shared-preferences", Context.MODE_PRIVATE);
        var appearance = app.getSharedPreferences("heir-appearance", Context.MODE_PRIVATE);
        String zoom = "text-scale-percent";
        assertFalse(HeirPreferencesProvider.importLauncherPreference(app, HeirIpcContract.KEY_VOICE_MODE, "115"));
        for (String invalid : new String[] { "0115", "115.0", " 115", "115%", "120", "", "151" }) {
            assertFalse(HeirPreferencesProvider.importLauncherPreference(app, key, invalid));
        }
        assertNull(HeirPreferencesProvider.readForCore(app, key));
        for (String offered : new String[] { "75", "100", "115", "130", "150" }) {
            assertTrue(shared.edit().clear().commit());
            assertTrue(HeirPreferencesProvider.importLauncherPreference(app, key, offered));
            assertEquals(offered, HeirPreferencesProvider.readForCore(app, key));
            assertFalse(appearance.contains(zoom));
        }
        assertTrue(HeirPreferencesProvider.writeForCore(app, key, "150"));
        assertEquals(150, appearance.getInt(zoom, 0));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, key, "115"));
        assertEquals("150", HeirPreferencesProvider.readForCore(app, key));
        assertTrue(HeirPreferencesProvider.removeForCore(app, key));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, key, "115"));
        assertNull(HeirPreferencesProvider.readForCore(app, key));
        assertFalse(appearance.contains(zoom));
        assertTrue(shared.edit().clear().commit());
        for (int nativeScale : new int[] { 100, 120 }) {
            assertTrue(appearance.edit().putInt(zoom, nativeScale).commit());
            assertTrue(HeirPreferencesProvider.importLauncherPreference(app, key, "115"));
            assertFalse(shared.contains(key));
            assertEquals(Integer.toString(nativeScale), HeirPreferencesProvider.readForCore(app, key));
        }
    }

    @Test public void aFailedWriteIsNotKeptUntilTheSameValueReachesDisk() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        String key = HeirIpcContract.KEY_TEXT_SCALE;
        var appearance = app.getSharedPreferences("heir-appearance", Context.MODE_PRIVATE);
        assertTrue(HeirPreferencesProvider.writeForCore(app, key, "100"));
        var resolver = shadowOf(app.getContentResolver());
        int initialNotifications = resolver.getNotifiedUris().size();

        Path file = app.getDataDir().toPath().resolve("shared_prefs/heir-shared-preferences.xml");
        Path previous = file.resolveSibling("original-preferences.xml");
        Path backup = file.resolveSibling(file.getFileName() + ".bak");
        Path blocked = file.resolve("blocked");
        Files.move(file, previous);
        Files.copy(previous, backup);
        Files.createDirectory(file);
        Files.createFile(blocked);
        try {
            assertFalse(HeirPreferencesProvider.writeForCore(app, key, "120"));
            assertEquals("120", HeirPreferencesProvider.readForCore(app, key));
            assertFalse(HeirPreferencesProvider.writeForCore(app, key, "120"));
            assertEquals(100, appearance.getInt("text-scale-percent", 0));
            assertEquals(initialNotifications, resolver.getNotifiedUris().size());
            assertFalse(HeirPreferencesProvider.importLauncherPreference(app, HeirIpcContract.KEY_LOCAL_MODEL, "gemma-4-e2b-it-q4"));
            assertFalse(HeirPreferencesProvider.importLauncherPreference(app, HeirIpcContract.KEY_LOCAL_MODEL, "gemma-4-e2b-it-q4"));
            assertFalse(HeirPreferencesProvider.importLauncherPreference(app, HeirIpcContract.KEY_AI_MODE, "local"));
            assertNull(HeirPreferencesProvider.readForCore(app, HeirIpcContract.KEY_AI_MODE));
        } finally {
            Files.delete(blocked);
            Files.delete(file);
            Files.delete(backup);
            Files.move(previous, file);
        }

        assertTrue(HeirPreferencesProvider.writeForCore(app, key, "120"));
        assertTrue(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains(">120</string>"));
        assertEquals(120, appearance.getInt("text-scale-percent", 0));
        assertTrue(HeirPreferencesProvider.writeForCore(app, key, "120"));
        assertEquals(initialNotifications + 1, resolver.getNotifiedUris().size());
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, HeirIpcContract.KEY_LOCAL_MODEL, "gemma-4-e2b-it-q4"));
        assertTrue(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains(">gemma-4-e2b-it-q4</string>"));
        assertTrue(HeirPreferencesProvider.removeForCore(app, HeirIpcContract.KEY_LLM_MODE));
        assertTrue(HeirPreferencesProvider.importLauncherPreference(app, HeirIpcContract.KEY_AI_MODE, "local"));
        assertNull(HeirPreferencesProvider.readForCore(app, HeirIpcContract.KEY_AI_MODE));
    }
}
