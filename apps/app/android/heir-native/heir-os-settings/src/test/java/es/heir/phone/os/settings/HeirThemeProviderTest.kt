package es.heir.phone.os.settings

import es.heir.phone.nativeipc.HeirThemeOverlayController
import es.heir.phone.nativeipc.InMemorySettingsPreferenceStore
import es.heir.phone.nativeipc.SettingsPreferenceStore
import es.heir.phone.nativeui.theme.HeirThemeContract
import es.heir.phone.nativeui.theme.HeirThemeMode
import es.heir.phone.nativeui.theme.HeirThemeSync
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeirThemeProviderTest {
    @Test
    fun providerResolvesPersistedThemeFromSharedPrefsStoreWithMaterialYouFallback() {
        val prefs = InMemorySettingsPreferenceStore()
        assertEquals(HeirThemeMode.MaterialYou, HeirThemeProvider.resolvePersistedThemeMode(prefs))

        prefs.putString(SettingsPreferenceStore.KEY_THEME_MODE, HeirThemeMode.TokyoNight.id)
        assertEquals(HeirThemeMode.TokyoNight, HeirThemeProvider.resolvePersistedThemeMode(prefs))

        prefs.putString(SettingsPreferenceStore.KEY_THEME_MODE, "corrupted-value")
        assertEquals(HeirThemeMode.MaterialYou, HeirThemeProvider.resolvePersistedThemeMode(prefs))
    }

    @Test
    fun providerProjectionDefaultsToActiveThemeModeAndBuildsExpectedRowValues() {
        val defaultColumns = HeirThemeProvider.resolveProjection(null)
        assertArrayEquals(arrayOf(HeirThemeContract.COLUMN_THEME_MODE), defaultColumns)

        val defaultRow = HeirThemeProvider.buildRowValues(defaultColumns, HeirThemeMode.Gruvbox)
        assertEquals(1, defaultRow.size)
        assertEquals("gruvbox", defaultRow[0])

        val customColumns = HeirThemeProvider.resolveProjection(
            arrayOf("unused_col", HeirThemeContract.COLUMN_THEME_MODE),
        )
        val customRow = HeirThemeProvider.buildRowValues(customColumns, HeirThemeMode.Everforest)
        assertNull(customRow[0])
        assertEquals("everforest", customRow[1])
    }

    @Test
    fun overlayControllerPersistsAndNotifiesOnSuccessAndSkipsNotificationOnRollback() {
        val prefs = InMemorySettingsPreferenceStore()
        val notified = mutableListOf<HeirThemeMode>()
        var failPackage: String? = null

        val backend = object : HeirThemeOverlayController.OverlayBackend {
            override fun isSupported(): Boolean = true

            override fun setEnabledExclusiveInCategory(overlayPackage: String): Boolean =
                overlayPackage != failPackage
        }

        val controller = HeirThemeOverlayController(
            backend = backend,
            prefs = prefs,
            phase1Bridge = null,
            onThemeChanged = { mode -> notified.add(mode) },
        )

        val reader = HeirThemeSync.ThemeModeReader {
            HeirThemeProvider.resolvePersistedThemeMode(prefs).id
        }

        assertEquals(HeirThemeMode.MaterialYou, HeirThemeSync.readActiveThemeMode(reader))

        controller.selectTheme(HeirThemeMode.TokyoNight)
        assertEquals(listOf(HeirThemeMode.TokyoNight), notified)
        assertEquals(HeirThemeMode.TokyoNight, HeirThemeSync.readActiveThemeMode(reader))

        failPackage = "es.heir.phone.heir.theme.gruvbox.launcher3"
        controller.selectTheme(HeirThemeMode.Gruvbox)
        assertEquals(listOf(HeirThemeMode.TokyoNight), notified)
        assertEquals(HeirThemeMode.TokyoNight, HeirThemeSync.readActiveThemeMode(reader))

        failPackage = null
        controller.selectTheme(HeirThemeMode.MaterialYou)
        assertEquals(listOf(HeirThemeMode.TokyoNight, HeirThemeMode.MaterialYou), notified)
        assertEquals(HeirThemeMode.MaterialYou, HeirThemeSync.readActiveThemeMode(reader))
    }
}
