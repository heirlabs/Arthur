package es.heir.phone.nativeui.theme

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeirThemeTokensTest {
    @Test
    fun materialYouIsStockDefaultAndSixCuratedPacksAreRegistered() {
        assertEquals(HeirThemeMode.MaterialYou, HeirThemeMode.Default)
        assertEquals(6, HeirThemeMode.CuratedPacks.size)
        assertEquals(
            listOf("ink-dark", "crisp-light", "tokyo-night", "gruvbox", "catppuccin", "everforest"),
            HeirThemeMode.CuratedPacks.map { it.id },
        )
        assertNull(HeirThemeRegistry.paletteFor(HeirThemeMode.MaterialYou))
        assertEquals(HeirThemeMode.TokyoNight, HeirThemeMode.fromId("TOKYO-NIGHT"))
        assertNull(HeirThemeMode.fromId("unknown-pack"))
    }

    @Test
    fun curatedPalettesMatchCatalogOklchHexTokensExactly() {
        assertEquals("#000000", HeirThemeRegistry.InkDark.backgroundHex)
        assertEquals("#8A93FF", HeirThemeRegistry.InkDark.primaryHex)
        assertEquals("8A93FF", HeirThemeRegistry.InkDark.seedHex)

        assertEquals("#FFFFFF", HeirThemeRegistry.CrispLight.backgroundHex)
        assertEquals("#0000FF", HeirThemeRegistry.CrispLight.primaryHex)
        assertFalse(HeirThemeRegistry.CrispLight.isDark)

        assertEquals("#161925", HeirThemeRegistry.TokyoNight.backgroundHex)
        assertEquals("#1E2333", HeirThemeRegistry.TokyoNight.cardHex)
        assertEquals("#7AA8FE", HeirThemeRegistry.TokyoNight.primaryHex)

        assertEquals("#23201C", HeirThemeRegistry.Gruvbox.backgroundHex)
        assertEquals("#F1BA44", HeirThemeRegistry.Gruvbox.primaryHex)

        assertEquals("#1C1D29", HeirThemeRegistry.Catppuccin.backgroundHex)
        assertEquals("#CCA6FC", HeirThemeRegistry.Catppuccin.primaryHex)

        assertEquals("#1B2527", HeirThemeRegistry.Everforest.backgroundHex)
        assertEquals("#A7C788", HeirThemeRegistry.Everforest.primaryHex)
    }

    @Test
    fun everyCuratedPackPassesWcagContrastAndExposesAllFourRroTargets() {
        for (palette in HeirThemeRegistry.allCuratedPalettes) {
            val fgBg = HeirThemeRegistry.contrastRatio(palette.foregroundHex, palette.backgroundHex)
            assertTrue("${palette.mode.id} fg/bg contrast $fgBg < 7.0", fgBg >= 7.0)

            val fgCard = HeirThemeRegistry.contrastRatio(palette.foregroundHex, palette.settingsCardSurfaceHex)
            assertTrue("${palette.mode.id} fg/card contrast $fgCard < 7.0", fgCard >= 7.0)

            val mutedBg = HeirThemeRegistry.contrastRatio(palette.mutedForegroundHex, palette.settingsCardSurfaceHex)
            assertTrue("${palette.mode.id} muted/card contrast $mutedBg < 4.5", mutedBg >= 4.5)

            val primaryOnPrimary = HeirThemeRegistry.contrastRatio(palette.primaryForegroundHex, palette.primaryHex)
            assertTrue("${palette.mode.id} primaryFg/primary contrast $primaryOnPrimary < 4.5", primaryOnPrimary >= 4.5)

            val primaryBg = HeirThemeRegistry.contrastRatio(palette.primaryHex, palette.backgroundHex)
            assertTrue("${palette.mode.id} primary/bg contrast $primaryBg < 4.5", primaryBg >= 4.5)

            val overlays = palette.overlays.allPackages
            assertEquals(4, overlays.size)
            assertTrue(overlays[0].endsWith(".framework"))
            assertTrue(overlays[1].endsWith(".systemui"))
            assertTrue(overlays[2].endsWith(".launcher3"))
            assertTrue(overlays[3].endsWith(".settings"))
            assertNotNull(HeirThemeRegistry.paletteFor(palette.mode))
        }
    }

    @Test
    fun material3ColorSchemeAndDarkPolarityResolveCleanly() {
        assertTrue(resolveIsDarkTheme(HeirThemeMode.MaterialYou, systemDarkTheme = true))
        assertFalse(resolveIsDarkTheme(HeirThemeMode.MaterialYou, systemDarkTheme = false))
        assertTrue(resolveIsDarkTheme(HeirThemeMode.TokyoNight, systemDarkTheme = false))
        assertFalse(resolveIsDarkTheme(HeirThemeMode.CrispLight, systemDarkTheme = true))

        val tokyoScheme = HeirThemeRegistry.TokyoNight.toMaterial3ColorScheme()
        assertEquals(hexColor("#161925"), tokyoScheme.background)
        assertEquals(hexColor("#7AA8FE"), tokyoScheme.primary)
        assertEquals(hexColor("#1E2333"), tokyoScheme.surfaceContainer)

        val crispScheme = HeirThemeRegistry.CrispLight.toMaterial3ColorScheme()
        assertEquals(hexColor("#F3F3F3"), crispScheme.background)
        assertEquals(hexColor("#0000FF"), crispScheme.primary)
        assertEquals(hexColor("#FFFFFF"), crispScheme.surfaceBright)
    }

    @Test
    fun themeContractMatchesActivePathAndParsesModesWithSafeFallback() {
        assertEquals(
            "content://es.heir.phone.os.settings.theme/active",
            HeirThemeContract.ACTIVE_THEME_URI_STRING,
        )
        assertTrue(HeirThemeContract.matchesActiveThemePath("/active"))
        assertTrue(HeirThemeContract.matchesActiveThemePath("active"))
        assertTrue(HeirThemeContract.matchesActiveThemePath(" /active/ "))
        assertFalse(HeirThemeContract.matchesActiveThemePath(null))
        assertFalse(HeirThemeContract.matchesActiveThemePath(""))
        assertFalse(HeirThemeContract.matchesActiveThemePath("/other"))
        assertFalse(HeirThemeContract.matchesActiveThemePath("/active/extra"))

        assertEquals(HeirThemeMode.TokyoNight, HeirThemeContract.parseThemeMode("tokyo-night"))
        assertEquals(HeirThemeMode.InkDark, HeirThemeContract.parseThemeMode(" INK-DARK "))
        assertEquals(HeirThemeMode.MaterialYou, HeirThemeContract.parseThemeMode(null))
        assertEquals(HeirThemeMode.MaterialYou, HeirThemeContract.parseThemeMode(""))
        assertEquals(HeirThemeMode.MaterialYou, HeirThemeContract.parseThemeMode("does-not-exist"))
        assertEquals(
            HeirThemeMode.CrispLight,
            HeirThemeContract.parseThemeMode("unknown", fallback = HeirThemeMode.CrispLight),
        )
    }

    @Test
    fun themeSyncReaderResolvesCuratedPacksAndFallsBackOnErrorOrUnset() {
        for (mode in HeirThemeMode.entries) {
            val resolved = HeirThemeSync.readActiveThemeMode(
                reader = HeirThemeSync.ThemeModeReader { mode.id },
            )
            assertEquals(mode, resolved)
        }

        assertEquals(
            HeirThemeMode.MaterialYou,
            HeirThemeSync.readActiveThemeMode(reader = HeirThemeSync.ThemeModeReader { null }),
        )
        assertEquals(
            HeirThemeMode.MaterialYou,
            HeirThemeSync.readActiveThemeMode(
                reader = HeirThemeSync.ThemeModeReader { throw SecurityException("provider unavailable") },
            ),
        )
    }

    @Test
    fun semanticColorsMatchCuratedPalettesAndMaterialYouFallback() {
        val tokyoScheme = HeirThemeRegistry.TokyoNight.toMaterial3ColorScheme()
        val tokyoSemantic = resolveHeirSemanticColors(
            themeMode = HeirThemeMode.TokyoNight,
            systemDarkTheme = false,
            colorScheme = tokyoScheme,
        )
        assertTrue(tokyoSemantic.isDark)
        assertEquals(hexColor("#161925"), tokyoSemantic.screenSurface)
        assertEquals(hexColor("#1E2333"), tokyoSemantic.cardSurface)
        assertEquals(hexColor("#97CD79"), tokyoSemantic.ok)

        val crispScheme = HeirThemeRegistry.CrispLight.toMaterial3ColorScheme()
        val crispSemantic = resolveHeirSemanticColors(
            themeMode = HeirThemeMode.CrispLight,
            systemDarkTheme = true,
            colorScheme = crispScheme,
        )
        assertFalse(crispSemantic.isDark)
        assertEquals(hexColor("#F3F3F3"), crispSemantic.screenSurface)
        assertEquals(hexColor("#FFFFFF"), crispSemantic.cardSurface)

        val dynamicLightSemantic = resolveHeirSemanticColors(
            themeMode = HeirThemeMode.MaterialYou,
            systemDarkTheme = false,
            colorScheme = crispScheme,
        )
        assertFalse(dynamicLightSemantic.isDark)
        assertEquals(crispScheme.surfaceContainer, dynamicLightSemantic.screenSurface)
        assertEquals(crispScheme.surfaceBright, dynamicLightSemantic.cardSurface)
    }

    @Test
    fun localeRootInvarianceAndStrictHexArgbValidation() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals(HeirThemeMode.InkDark, HeirThemeMode.fromId("INK-DARK"))
            assertEquals(HeirThemeMode.CrispLight, HeirThemeMode.fromId("CRISP-LIGHT"))
            assertEquals("8A93FF", HeirThemeRegistry.InkDark.seedHex)
            assertEquals("7AA8FE", HeirThemeRegistry.TokyoNight.seedHex)
        } finally {
            Locale.setDefault(originalLocale)
        }

        assertEquals(0xFF161925L, HeirThemeRegistry.parseHexArgb("#161925"))
        for (badHex in listOf("-12345", "+12345", "#-12345", "#12345", "#1234567", "#12345G", "")) {
            val rejected = runCatching { HeirThemeRegistry.parseHexArgb(badHex) }.isFailure
            assertTrue("Expected parseHexArgb to reject '$badHex'", rejected)
        }
    }
}
