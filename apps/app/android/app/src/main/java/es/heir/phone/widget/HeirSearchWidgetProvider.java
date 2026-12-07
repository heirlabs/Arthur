package es.heir.phone.widget;

import es.heir.phone.R;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Tier-1 standalone Ask Arthur search bar AppWidget synchronized with {@link HeirWidgetTheme}. */
public final class HeirSearchWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "es.heir.phone.widget.SEARCH_REFRESH";
    public static final String ACTION_LAUNCH_ASK = "es.heir.phone.widget.SEARCH_ASK";
    public static final String ACTION_LAUNCH_VOICE = "es.heir.phone.widget.SEARCH_VOICE";

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int widgetId : appWidgetIds) {
            manager.updateAppWidget(widgetId, buildViews(context));
        }
    }

    @Override public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent == null) return;
        String action = intent.getAction();
        if (ACTION_REFRESH.equals(action)) {
            refreshAll(context);
        } else if (ACTION_LAUNCH_ASK.equals(action) || ACTION_LAUNCH_VOICE.equals(action)) {
            boolean startVoice = ACTION_LAUNCH_VOICE.equals(action);
            HeirWidgetTheme.LaunchTarget target = HeirWidgetTheme.resolveSearchTarget(
                startVoice,
                pkg -> HeirWidgetTheme.isTrustedCompanionInstalled(context, pkg)
            );
            HeirWidgetTheme.launchOrFallbackOverlay(context, target, "search-widget", startVoice);
        }
    }

    /** Re-renders all placed instances of {@link HeirSearchWidgetProvider}. */
    public static void refreshAll(Context context) {
        if (context == null) return;
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) return;
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, HeirSearchWidgetProvider.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews views = buildViews(context);
        for (int widgetId : ids) {
            manager.updateAppWidget(widgetId, views);
        }
    }

    private static RemoteViews buildViews(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.heir_search_widget);
        HeirWidgetTheme.WidgetPalette palette = HeirWidgetTheme.resolve(context);
        views.setInt(R.id.heir_search_widget_root, "setBackgroundResource", palette.searchBackgroundRes());
        views.setInt(R.id.heir_search_widget_dot, "setColorFilter", palette.accentColor());
        views.setTextColor(R.id.heir_search_widget_label, palette.mutedColor());
        views.setInt(R.id.heir_search_widget_mic, "setColorFilter", palette.foregroundColor());

        HeirWidgetTheme.LaunchTarget askTarget = HeirWidgetTheme.resolveSearchTarget(
            false,
            pkg -> HeirWidgetTheme.isTrustedCompanionInstalled(context, pkg)
        );
        Intent askFallback = new Intent(context, HeirSearchWidgetProvider.class).setAction(ACTION_LAUNCH_ASK);
        PendingIntent askPending = HeirWidgetTheme.buildPendingIntent(context, 201, askTarget, askFallback);
        views.setOnClickPendingIntent(R.id.heir_search_widget_root, askPending);

        HeirWidgetTheme.LaunchTarget voiceTarget = HeirWidgetTheme.resolveSearchTarget(
            true,
            pkg -> HeirWidgetTheme.isTrustedCompanionInstalled(context, pkg)
        );
        Intent voiceFallback = new Intent(context, HeirSearchWidgetProvider.class).setAction(ACTION_LAUNCH_VOICE);
        PendingIntent voicePending = HeirWidgetTheme.buildPendingIntent(context, 202, voiceTarget, voiceFallback);
        views.setOnClickPendingIntent(R.id.heir_search_widget_mic, voicePending);
        return views;
    }
}
