package es.heir.phone.nativeapp.common.theme

import es.heir.phone.nativeui.theme.HeirThemeMode
import es.heir.phone.nativeui.theme.HeirThemeRegistry
import es.heir.phone.nativeui.theme.hexColor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeirAppThemeTest {
    @Test
    fun curatedPacksApplyCanonicalPaletteAndOverrideSystemPolarity() {
        for (palette in HeirThemeRegistry.allCuratedPalettes) {
            val resolvedOnLight = resolveHeirAppTheme(
                themeMode = palette.mode,
                systemDarkTheme = false,
                dynamicColor = true,
            )
            assertEquals(palette.isDark, resolvedOnLight.isDark)
            assertEquals(hexColor(palette.settingsCanvasHex), resolvedOnLight.colorScheme.background)
            assertEquals(hexColor(palette.primaryHex), resolvedOnLight.colorScheme.primary)

            val resolvedOnDark = resolveHeirAppTheme(
                themeMode = palette.mode,
                systemDarkTheme = true,
                dynamicColor = true,
            )
            assertEquals(palette.isDark, resolvedOnDark.isDark)
            assertEquals(resolvedOnLight.colorScheme.primary, resolvedOnDark.colorScheme.primary)
        }
    }

    @Test
    fun materialYouFollowsSystemDarkLightAndDynamicSchemeWhenAvailable() {
        val dynamicDark = darkColorScheme(primary = Color(0xFF112233))
        val dynamicLight = lightColorScheme(primary = Color(0xFF445566))

        val darkDynamic = resolveHeirAppTheme(
            themeMode = HeirThemeMode.MaterialYou,
            systemDarkTheme = true,
            dynamicColor = true,
            dynamicColorSchemeProvider = { dark -> if (dark) dynamicDark else dynamicLight },
        )
        assertTrue(darkDynamic.isDark)
        assertEquals(Color(0xFF112233), darkDynamic.colorScheme.primary)

        val lightDynamic = resolveHeirAppTheme(
            themeMode = HeirThemeMode.MaterialYou,
            systemDarkTheme = false,
            dynamicColor = true,
            dynamicColorSchemeProvider = { dark -> if (dark) dynamicDark else dynamicLight },
        )
        assertFalse(lightDynamic.isDark)
        assertEquals(Color(0xFF445566), lightDynamic.colorScheme.primary)

        val darkFallback = resolveHeirAppTheme(
            themeMode = HeirThemeMode.MaterialYou,
            systemDarkTheme = true,
            dynamicColor = false,
        )
        assertTrue(darkFallback.isDark)
        assertEquals(Color(0xFFA8C7FA), darkFallback.colorScheme.primary)

        val lightFallback = resolveHeirAppTheme(
            themeMode = HeirThemeMode.MaterialYou,
            systemDarkTheme = false,
            dynamicColor = false,
        )
        assertFalse(lightFallback.isDark)
        assertEquals(Color(0xFF0B57D0), lightFallback.colorScheme.primary)
    }
}
