package es.heir.phone.runtime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;

public final class HeirThinThemeSyncTest {
    @Test public void curatedPaletteLookupMatchesAllSixPacksAndIgnoresMaterialYou() {
        assertEquals(HeirThinThemeSync.INK_DARK, HeirThinThemeSync.curatedPaletteForMode("ink-dark"));
        assertEquals(HeirThinThemeSync.CRISP_LIGHT, HeirThinThemeSync.curatedPaletteForMode(" CRISP-LIGHT "));
        assertEquals(HeirThinThemeSync.TOKYO_NIGHT, HeirThinThemeSync.curatedPaletteForMode("tokyo-night"));
        assertEquals(HeirThinThemeSync.GRUVBOX, HeirThinThemeSync.curatedPaletteForMode("gruvbox"));
        assertEquals(HeirThinThemeSync.CATPPUCCIN, HeirThinThemeSync.curatedPaletteForMode("catppuccin"));
        assertEquals(HeirThinThemeSync.EVERFOREST, HeirThinThemeSync.curatedPaletteForMode("everforest"));

        assertNull(HeirThinThemeSync.curatedPaletteForMode("material-you"));
        assertNull(HeirThinThemeSync.curatedPaletteForMode(""));
        assertNull(HeirThinThemeSync.curatedPaletteForMode(null));
        assertNull(HeirThinThemeSync.curatedPaletteForMode("unknown-pack"));

        for (String darkId : List.of("ink-dark", "tokyo-night", "gruvbox", "catppuccin", "everforest")) {
            HeirThinThemeSync.Palette palette = HeirThinThemeSync.curatedPaletteForMode(darkId);
            assertTrue(palette.isDark());
            assertTrue(palette.isCuratedPack());
        }
        assertFalse(HeirThinThemeSync.CRISP_LIGHT.isDark());
        assertTrue(HeirThinThemeSync.CRISP_LIGHT.isCuratedPack());
    }

    @Test public void resolvePrioritizesCuratedPackOverAppearancePreferenceAndSystemMode() {
        HeirThinThemeSync.Palette tokyoOverLight = HeirThinThemeSync.resolve(
            "tokyo-night",
            "{\"theme\":\"Light\"}",
            false
        );
        assertEquals(HeirThinThemeSync.TOKYO_NIGHT, tokyoOverLight);
        assertEquals(0xFF161925, tokyoOverLight.backgroundColor());
        assertTrue(tokyoOverLight.isDark());

        HeirThinThemeSync.Palette crispOverDark = HeirThinThemeSync.resolve(
            "crisp-light",
            "{\"theme\":\"Dark\"}",
            true
        );
        assertEquals(HeirThinThemeSync.CRISP_LIGHT, crispOverDark);
        assertEquals(0xFFFFFFFF, crispOverDark.backgroundColor());
        assertFalse(crispOverDark.isDark());
    }

    @Test public void resolveFallsBackToAppearancePreferenceThenSystemNightModeWhenDynamicOrAbsent() {
        HeirThinThemeSync.Palette prefDark = HeirThinThemeSync.resolve("material-you", "{\"theme\":\"Dark\"}", false);
        assertEquals(HeirThinThemeSync.DYNAMIC_DARK, prefDark);
        assertFalse(prefDark.isCuratedPack());
        assertTrue(prefDark.isDark());

        HeirThinThemeSync.Palette prefLight = HeirThinThemeSync.resolve(null, "{\"theme\":\"Light\"}", true);
        assertEquals(HeirThinThemeSync.DYNAMIC_LIGHT, prefLight);
        assertFalse(prefLight.isCuratedPack());
        assertFalse(prefLight.isDark());

        HeirThinThemeSync.Palette systemDark = HeirThinThemeSync.resolve("material-you", "{\"theme\":\"System\"}", true);
        assertEquals(HeirThinThemeSync.DYNAMIC_DARK, systemDark);
        assertTrue(systemDark.isDark());

        HeirThinThemeSync.Palette malformedFallback = HeirThinThemeSync.resolve(null, "{bad-json", true);
        assertEquals(HeirThinThemeSync.DYNAMIC_DARK, malformedFallback);

        HeirThinThemeSync.Palette systemLight = HeirThinThemeSync.resolve(null, null, false);
        assertEquals(HeirThinThemeSync.DYNAMIC_LIGHT, systemLight);
        assertFalse(systemLight.isDark());
    }

    @Test public void readTrustedThemeModeRefusesUntrustedSettingsPackage() {
        AtomicBoolean called = new AtomicBoolean(false);
        String untrusted = HeirThinThemeSync.readTrustedThemeMode(false, () -> {
            called.set(true);
            return "tokyo-night";
        });
        assertNull(untrusted);
        assertFalse(called.get());

        String trusted = HeirThinThemeSync.readTrustedThemeMode(true, () -> "  tokyo-night  ");
        assertEquals("tokyo-night", trusted);

        String throwing = HeirThinThemeSync.readTrustedThemeMode(true, () -> {
            throw new SecurityException("denied");
        });
        assertNull(throwing);
    }

    @Test public void buildWebThemeScriptInjectsCuratedTokensAndClearsOnDynamicMode() {
        String tokyoScript = HeirThinThemeSync.buildWebThemeScript(HeirThinThemeSync.TOKYO_NIGHT);
        assertTrue(tokyoScript.contains(HeirThinThemeSync.STYLE_ELEMENT_ID));
        assertTrue(tokyoScript.contains("tokyo-night"));
        assertTrue(tokyoScript.contains(":root.light[data-heir-theme=\\\"tokyo-night\\\"]"));
        assertTrue(tokyoScript.contains("--background:#161925"));
        assertTrue(tokyoScript.contains("--primary:#7AA8FE"));
        assertTrue(tokyoScript.contains("data-heir-surface-overlay"));
        assertTrue(tokyoScript.contains("root.classList.toggle('dark', true)"));
        assertTrue(tokyoScript.contains("root.classList.toggle('light', false)"));
        assertTrue(tokyoScript.contains("heir-theme-change"));

        String dynamicDarkScript = HeirThinThemeSync.buildWebThemeScript(HeirThinThemeSync.DYNAMIC_DARK);
        assertTrue(dynamicDarkScript.contains("const hadPack = Boolean(existing) || root.hasAttribute('data-heir-theme')"));
        assertTrue(dynamicDarkScript.contains("if (existing) existing.remove()"));
        assertTrue(dynamicDarkScript.contains("root.removeAttribute('data-heir-theme')"));
        assertTrue(dynamicDarkScript.contains("root.style.removeProperty('background-color')"));
        assertTrue(dynamicDarkScript.contains("if (hadPack) { root.classList.toggle('dark', true); root.classList.toggle('light', false); }"));
        assertTrue(dynamicDarkScript.contains("themeId: null, isDark: true"));

        String dynamicLightScript = HeirThinThemeSync.buildWebThemeScript(HeirThinThemeSync.DYNAMIC_LIGHT);
        assertTrue(dynamicLightScript.contains("if (hadPack) { root.classList.toggle('dark', false); root.classList.toggle('light', true); }"));
        assertTrue(dynamicLightScript.contains("themeId: null, isDark: false"));
    }

    @Test public void effectiveSystemBarDarkOverridesWithCuratedPackAndPassesThroughDynamic() {
        assertTrue(HeirThinThemeSync.effectiveSystemBarDark(HeirThinThemeSync.TOKYO_NIGHT, false));
        assertTrue(HeirThinThemeSync.effectiveSystemBarDark(HeirThinThemeSync.INK_DARK, false));
        assertFalse(HeirThinThemeSync.effectiveSystemBarDark(HeirThinThemeSync.CRISP_LIGHT, true));
        assertFalse(HeirThinThemeSync.effectiveSystemBarDark(HeirThinThemeSync.DYNAMIC_DARK, false));
        assertTrue(HeirThinThemeSync.effectiveSystemBarDark(HeirThinThemeSync.DYNAMIC_LIGHT, true));
        assertTrue(HeirThinThemeSync.effectiveSystemBarDark(null, true));
        assertFalse(HeirThinThemeSync.effectiveSystemBarDark(null, false));
    }

    @Test public void curatedPalettesMatchOpaqueBackgroundColorsAndHexFormat() {
        for (String id : List.of("ink-dark", "crisp-light", "tokyo-night", "gruvbox", "catppuccin", "everforest")) {
            HeirThinThemeSync.Palette palette = HeirThinThemeSync.curatedPaletteForMode(id);
            int expectedArgb = (int) (0xFF000000L | Long.parseLong(palette.backgroundHex().substring(1), 16));
            assertEquals(expectedArgb, palette.backgroundColor());
            assertTrue(palette.backgroundHex().matches("^#[0-9A-F]{6}$"));
            assertTrue(palette.primaryHex().matches("^#[0-9A-F]{6}$"));
            assertTrue(HeirThinThemeSync.buildCuratedCss(palette).contains("--background:" + palette.backgroundHex()));
        }
    }
}
