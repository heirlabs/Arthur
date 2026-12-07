package es.heir.phone.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import es.heir.phone.R;
import es.heir.phone.overlay.HeirVoiceInteractionService;
import android.app.Application;
import android.app.PendingIntent;
import android.content.Intent;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowPendingIntent;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
public final class HeirWidgetThemeTest {

    @Test
    public void curatedSixPacksResolveExactPaletteColorsAndDistinctDrawables() {
        HeirWidgetTheme.WidgetPalette inkDark = HeirWidgetTheme.resolvePalette("ink-dark", false);
        assertEquals("ink-dark", inkDark.id());
        assertTrue(inkDark.isDark());
        assertTrue(inkDark.isCuratedPack());
        assertEquals(R.drawable.heir_day_widget_bg_ink_dark, inkDark.dayBackgroundRes());
        assertEquals(R.drawable.heir_search_widget_bg_ink_dark, inkDark.searchBackgroundRes());
        assertEquals(0xFFFFFFFF, inkDark.foregroundColor());
        assertEquals(0xFF8F8F8F, inkDark.mutedColor());
        assertEquals(0xFF8A93FF, inkDark.accentColor());

        HeirWidgetTheme.WidgetPalette crispLight = HeirWidgetTheme.resolvePalette("crisp-light", true);
        assertEquals("crisp-light", crispLight.id());
        assertFalse(crispLight.isDark());
        assertTrue(crispLight.isCuratedPack());
        assertEquals(R.drawable.heir_day_widget_bg_crisp_light, crispLight.dayBackgroundRes());
        assertEquals(R.drawable.heir_search_widget_bg_crisp_light, crispLight.searchBackgroundRes());
        assertEquals(0xFF000000, crispLight.foregroundColor());
        assertEquals(0xFF666666, crispLight.mutedColor());
        assertEquals(0xFF0000FF, crispLight.accentColor());

        HeirWidgetTheme.WidgetPalette tokyoNight = HeirWidgetTheme.resolvePalette("  Tokyo-Night  ", false);
        assertEquals("tokyo-night", tokyoNight.id());
        assertTrue(tokyoNight.isDark());
        assertEquals(R.drawable.heir_day_widget_bg_tokyo_night, tokyoNight.dayBackgroundRes());
        assertEquals(R.drawable.heir_search_widget_bg_tokyo_night, tokyoNight.searchBackgroundRes());
        assertEquals(0xFFC7D2F3, tokyoNight.foregroundColor());
        assertEquals(0xFF9CA4BB, tokyoNight.mutedColor());
        assertEquals(0xFF7AA8FE, tokyoNight.accentColor());

        HeirWidgetTheme.WidgetPalette gruvbox = HeirWidgetTheme.resolvePalette("gruvbox", false);
        assertEquals("gruvbox", gruvbox.id());
        assertEquals(R.drawable.heir_day_widget_bg_gruvbox, gruvbox.dayBackgroundRes());
        assertEquals(R.drawable.heir_search_widget_bg_gruvbox, gruvbox.searchBackgroundRes());
        assertEquals(0xFFEADBBE, gruvbox.foregroundColor());
        assertEquals(0xFFBAAE9C, gruvbox.mutedColor());
        assertEquals(0xFFF1BA44, gruvbox.accentColor());

        HeirWidgetTheme.WidgetPalette catppuccin = HeirWidgetTheme.resolvePalette("catppuccin", false);
        assertEquals("catppuccin", catppuccin.id());
        assertEquals(R.drawable.heir_day_widget_bg_catppuccin, catppuccin.dayBackgroundRes());
        assertEquals(R.drawable.heir_search_widget_bg_catppuccin, catppuccin.searchBackgroundRes());
        assertEquals(0xFFCED7F0, catppuccin.foregroundColor());
        assertEquals(0xFFAAAFC2, catppuccin.mutedColor());
        assertEquals(0xFFCCA6FC, catppuccin.accentColor());

        HeirWidgetTheme.WidgetPalette everforest = HeirWidgetTheme.resolvePalette("everforest", false);
        assertEquals("everforest", everforest.id());
        assertEquals(R.drawable.heir_day_widget_bg_everforest, everforest.dayBackgroundRes());
        assertEquals(R.drawable.heir_search_widget_bg_everforest, everforest.searchBackgroundRes());
        assertEquals(0xFFD9D1BA, everforest.foregroundColor());
        assertEquals(0xFFADB2A2, everforest.mutedColor());
        assertEquals(0xFFA7C788, everforest.accentColor());

        Set<Integer> dayDrawables = new HashSet<>();
        Set<Integer> searchDrawables = new HashSet<>();
        for (HeirWidgetTheme.WidgetPalette p : new HeirWidgetTheme.WidgetPalette[] {
            inkDark, crispLight, tokyoNight, gruvbox, catppuccin, everforest
        }) {
            dayDrawables.add(p.dayBackgroundRes());
            searchDrawables.add(p.searchBackgroundRes());
            assertNotEquals(p.dayBackgroundRes(), p.searchBackgroundRes());
        }
        assertEquals(6, dayDrawables.size());
        assertEquals(6, searchDrawables.size());

        HeirWidgetTheme.WidgetPalette dynamicDark = HeirWidgetTheme.resolvePalette("material-you", true);
        assertFalse(dynamicDark.isCuratedPack());
        assertTrue(dynamicDark.isDark());
        assertEquals(R.drawable.heir_day_widget_bg, dynamicDark.dayBackgroundRes());
        assertEquals(R.drawable.heir_search_widget_bg, dynamicDark.searchBackgroundRes());

        HeirWidgetTheme.WidgetPalette dynamicLight = HeirWidgetTheme.resolvePalette(null, false);
        assertFalse(dynamicLight.isCuratedPack());
        assertFalse(dynamicLight.isDark());
        assertEquals(R.drawable.heir_day_widget_bg, dynamicLight.dayBackgroundRes());
        assertEquals(R.drawable.heir_search_widget_bg, dynamicLight.searchBackgroundRes());
        assertEquals(dynamicDark, HeirWidgetTheme.resolvePalette("unknown-theme", true));
    }

    @Test
    public void searchTargetPrefersNativeOverlayThenAssistantThenNullFallback() {
        Set<String> allInstalled = Set.of(
            HeirWidgetTheme.NATIVE_OVERLAY_PACKAGE,
            HeirWidgetTheme.NATIVE_ASSISTANT_PACKAGE
        );
        HeirWidgetTheme.LaunchTarget askOverlay = HeirWidgetTheme.resolveSearchTarget(false, allInstalled::contains);
        assertNotNull(askOverlay);
        assertEquals(HeirWidgetTheme.NATIVE_OVERLAY_PACKAGE, askOverlay.packageName());
        assertEquals(HeirWidgetTheme.NATIVE_OVERLAY_ACTIVITY, askOverlay.className());
        assertEquals(HeirWidgetTheme.ACTION_OVERLAY_ASK_HEIR, askOverlay.action());
        assertEquals("search-widget", askOverlay.launchSource());
        assertFalse(askOverlay.startVoice());

        HeirWidgetTheme.LaunchTarget voiceOverlay = HeirWidgetTheme.resolveSearchTarget(true, allInstalled::contains);
        assertNotNull(voiceOverlay);
        assertEquals(HeirWidgetTheme.NATIVE_OVERLAY_PACKAGE, voiceOverlay.packageName());
        assertTrue(voiceOverlay.startVoice());

        Set<String> assistantOnly = Set.of(HeirWidgetTheme.NATIVE_ASSISTANT_PACKAGE);
        HeirWidgetTheme.LaunchTarget assistantTarget = HeirWidgetTheme.resolveSearchTarget(true, assistantOnly::contains);
        assertNotNull(assistantTarget);
        assertEquals(HeirWidgetTheme.NATIVE_ASSISTANT_PACKAGE, assistantTarget.packageName());
        assertEquals(HeirWidgetTheme.NATIVE_ASSISTANT_ACTIVITY, assistantTarget.className());
        assertEquals(Intent.ACTION_MAIN, assistantTarget.action());
        assertTrue(assistantTarget.startVoice());

        assertNull(HeirWidgetTheme.resolveSearchTarget(false, pkg -> false));
        assertNull(HeirWidgetTheme.resolveSearchTarget(true, null));
    }

    @Test
    public void dayTargetPrefersCalendarThenOverlayThenAssistantThenNullFallback() {
        Set<String> fullSuite = Set.of(
            HeirWidgetTheme.THIN_CALENDAR_PACKAGE,
            HeirWidgetTheme.NATIVE_OVERLAY_PACKAGE,
            HeirWidgetTheme.NATIVE_ASSISTANT_PACKAGE
        );
        HeirWidgetTheme.LaunchTarget calendar = HeirWidgetTheme.resolveDayTarget(fullSuite::contains);
        assertNotNull(calendar);
        assertEquals(HeirWidgetTheme.THIN_CALENDAR_PACKAGE, calendar.packageName());
        assertEquals(HeirWidgetTheme.THIN_APP_ACTIVITY, calendar.className());
        assertEquals("day-widget", calendar.launchSource());
        assertFalse(calendar.startVoice());

        Set<String> overlayAndAssistant = Set.of(
            HeirWidgetTheme.NATIVE_OVERLAY_PACKAGE,
            HeirWidgetTheme.NATIVE_ASSISTANT_PACKAGE
        );
        HeirWidgetTheme.LaunchTarget overlay = HeirWidgetTheme.resolveDayTarget(overlayAndAssistant::contains);
        assertNotNull(overlay);
        assertEquals(HeirWidgetTheme.NATIVE_OVERLAY_PACKAGE, overlay.packageName());
        assertEquals(HeirWidgetTheme.ACTION_OVERLAY_ASK_HEIR, overlay.action());

        Set<String> assistantOnly = Set.of(HeirWidgetTheme.NATIVE_ASSISTANT_PACKAGE);
        HeirWidgetTheme.LaunchTarget assistant = HeirWidgetTheme.resolveDayTarget(assistantOnly::contains);
        assertNotNull(assistant);
        assertEquals(HeirWidgetTheme.NATIVE_ASSISTANT_PACKAGE, assistant.packageName());

        assertNull(HeirWidgetTheme.resolveDayTarget(pkg -> false));
    }

    @Test
    public void buildActivityIntentAndPendingIntentUseDirectActivityForNativeTargetsAndBroadcastForFallback() {
        Application app = RuntimeEnvironment.getApplication();
        HeirWidgetTheme.LaunchTarget voiceTarget = new HeirWidgetTheme.LaunchTarget(
            HeirWidgetTheme.NATIVE_OVERLAY_PACKAGE,
            HeirWidgetTheme.NATIVE_OVERLAY_ACTIVITY,
            HeirWidgetTheme.ACTION_OVERLAY_ASK_HEIR,
            "search-widget",
            true
        );

        Intent intent = HeirWidgetTheme.buildActivityIntent(voiceTarget);
        assertEquals(HeirWidgetTheme.ACTION_OVERLAY_ASK_HEIR, intent.getAction());
        assertNotNull(intent.getComponent());
        assertEquals(HeirWidgetTheme.NATIVE_OVERLAY_PACKAGE, intent.getComponent().getPackageName());
        assertEquals(HeirWidgetTheme.NATIVE_OVERLAY_ACTIVITY, intent.getComponent().getClassName());
        assertEquals("search-widget", intent.getStringExtra(HeirWidgetTheme.EXTRA_LAUNCH_SOURCE));
        assertEquals("search-widget", intent.getStringExtra(HeirVoiceInteractionService.EXTRA_ENTRY_SOURCE));
        assertTrue(intent.getBooleanExtra(HeirWidgetTheme.EXTRA_START_VOICE, false));
        assertTrue(intent.getBooleanExtra(HeirVoiceInteractionService.EXTRA_START_VOICE, false));
        assertEquals(
            Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP,
            intent.getFlags()
        );

        Intent fallback = new Intent(app, HeirSearchWidgetProvider.class)
            .setAction(HeirSearchWidgetProvider.ACTION_LAUNCH_VOICE);
        PendingIntent nativePending = HeirWidgetTheme.buildPendingIntent(app, 202, voiceTarget, fallback);
        ShadowPendingIntent shadowNative = shadowOf(nativePending);
        assertTrue(shadowNative.isActivityIntent());
        assertTrue((shadowNative.getFlags() & PendingIntent.FLAG_IMMUTABLE) != 0);
        assertTrue((shadowNative.getFlags() & PendingIntent.FLAG_UPDATE_CURRENT) != 0);
        assertEquals(HeirWidgetTheme.NATIVE_OVERLAY_ACTIVITY, shadowNative.getSavedIntent().getComponent().getClassName());

        PendingIntent fallbackPending = HeirWidgetTheme.buildPendingIntent(app, 202, null, fallback);
        ShadowPendingIntent shadowFallback = shadowOf(fallbackPending);
        assertTrue(shadowFallback.isBroadcastIntent());
        assertEquals(HeirSearchWidgetProvider.ACTION_LAUNCH_VOICE, shadowFallback.getSavedIntent().getAction());
    }
}
