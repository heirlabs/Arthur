package es.heir.phone.widget;

import es.heir.phone.R;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Native Heir Day widget styled in HEIR monochrome with 30dp radius and #0000FF accent dot. */
public final class HeirDayWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "es.heir.phone.widget.DAY_REFRESH";
    public static final String ACTION_OPEN_DAY = "es.heir.phone.widget.DAY_OPEN";

    private static final String CACHE_PREFS = "heir-widget-cache";
    private static final String KEY_SUMMARY_TITLE = "day_summary_title";
    private static final String KEY_SUMMARY_SUBTITLE = "day_summary_subtitle";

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
        } else if (ACTION_OPEN_DAY.equals(action)) {
            HeirWidgetTheme.LaunchTarget target = HeirWidgetTheme.resolveDayTarget(
                pkg -> HeirWidgetTheme.isTrustedCompanionInstalled(context, pkg)
            );
            HeirWidgetTheme.launchOrFallbackOverlay(context, target, "day-widget", false);
        }
    }

    /** Persists a bounded day-summary card headline and refreshes all active Heir Day widgets. */
    public static void updateSummary(Context context, String title, String subtitle) {
        if (context == null) return;
        SharedPreferences.Editor editor = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE).edit();
        if (title == null || title.isBlank()) editor.remove(KEY_SUMMARY_TITLE);
        else editor.putString(KEY_SUMMARY_TITLE, title.trim());
        if (subtitle == null || subtitle.isBlank()) editor.remove(KEY_SUMMARY_SUBTITLE);
        else editor.putString(KEY_SUMMARY_SUBTITLE, subtitle.trim());
        editor.apply();
        refreshAll(context);
    }

    /** Re-renders all placed instances of {@link HeirDayWidgetProvider}. */
    public static void refreshAll(Context context) {
        if (context == null) return;
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) return;
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, HeirDayWidgetProvider.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews views = buildViews(context);
        for (int widgetId : ids) {
            manager.updateAppWidget(widgetId, views);
        }
    }

    private static RemoteViews buildViews(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.heir_day_widget);
        HeirWidgetTheme.WidgetPalette palette = HeirWidgetTheme.resolve(context);
        views.setInt(R.id.heir_day_widget_root, "setBackgroundResource", palette.dayBackgroundRes());
        views.setInt(R.id.heir_day_widget_dot, "setColorFilter", palette.accentColor());
        views.setTextColor(R.id.heir_day_weekday, palette.mutedColor());
        views.setTextColor(R.id.heir_day_date, palette.foregroundColor());
        views.setTextColor(R.id.heir_day_summary, palette.foregroundColor());
        views.setTextColor(R.id.heir_day_meta, palette.mutedColor());

        Date now = new Date();
        String weekday = new SimpleDateFormat("EEEE", Locale.getDefault()).format(now);
        String dateText = new SimpleDateFormat("MMM d", Locale.getDefault()).format(now);
        SharedPreferences cache = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE);
        String summaryTitle = cache.getString(KEY_SUMMARY_TITLE, null);
        String summarySubtitle = cache.getString(KEY_SUMMARY_SUBTITLE, null);

        views.setTextViewText(R.id.heir_day_weekday, weekday);
        views.setTextViewText(R.id.heir_day_date, dateText);
        views.setTextViewText(
            R.id.heir_day_summary,
            summaryTitle != null && !summaryTitle.isBlank()
                ? summaryTitle
                : context.getString(R.string.heir_day_widget_default_summary)
        );
        views.setTextViewText(
            R.id.heir_day_meta,
            summarySubtitle != null && !summarySubtitle.isBlank()
                ? summarySubtitle
                : context.getString(R.string.heir_day_widget_default_meta)
        );

        HeirWidgetTheme.LaunchTarget nativeTarget = HeirWidgetTheme.resolveDayTarget(
            pkg -> HeirWidgetTheme.isTrustedCompanionInstalled(context, pkg)
        );
        Intent fallbackBroadcast = new Intent(context, HeirDayWidgetProvider.class).setAction(ACTION_OPEN_DAY);
        PendingIntent pendingOpen = HeirWidgetTheme.buildPendingIntent(context, 101, nativeTarget, fallbackBroadcast);
        views.setOnClickPendingIntent(R.id.heir_day_widget_root, pendingOpen);
        return views;
    }
}
