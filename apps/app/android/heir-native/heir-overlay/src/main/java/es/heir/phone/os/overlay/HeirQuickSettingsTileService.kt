package es.heir.phone.os.overlay

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Pure-Kotlin launch intent contract for [HeirQuickSettingsTileService],
 * testable on the JVM without requiring Android framework inflation.
 */
data class QuickSettingsLaunchContract(
    val action: String,
    val targetPackage: String,
    val targetActivityClass: String,
    val flags: Int,
    val launchSource: String,
) {
    fun toAndroidIntent(): Intent = Intent(action).apply {
        component = ComponentName(targetPackage, targetActivityClass)
        addFlags(flags)
        putExtra(HeirAssistSheetActivity.EXTRA_LAUNCH_SOURCE, launchSource)
    }
}

/**
 * Real Android Quick Settings tile ("Ask Arthur") that launches [HeirAssistSheetActivity]
 * directly from Android's Quick Settings shade using [startActivityAndCollapse] with
 * an immutable [PendingIntent] on API 34+ (Android 14-16+).
 */
class HeirQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        tile.label = getString(R.string.ask_heir_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(R.string.qs_tile_subtitle)
        }
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val launch = Runnable { launchAssistSheet() }
        if (isLocked) {
            unlockAndRun(launch)
        } else {
            launch.run()
        }
    }

    private fun launchAssistSheet() {
        val contract = buildLaunchContract(packageName)
        val intent = contract.toAndroidIntent()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQUEST_CODE_QS_LAUNCH,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        const val REQUEST_CODE_QS_LAUNCH: Int = 0x414C
        const val SOURCE_QUICK_SETTINGS_TILE: String = "quick_settings_tile"
        const val TARGET_ACTIVITY_CLASS: String = "es.heir.phone.os.overlay.HeirAssistSheetActivity"
        const val LAUNCH_FLAGS: Int =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP

        /** Builds the deterministic intent contract used by the Quick Settings tile. */
        fun buildLaunchContract(targetPackage: String = "es.heir.phone.os.overlay"): QuickSettingsLaunchContract =
            QuickSettingsLaunchContract(
                action = HeirAssistSheetActivity.ACTION_TEXT_ASK,
                targetPackage = targetPackage,
                targetActivityClass = TARGET_ACTIVITY_CLASS,
                flags = LAUNCH_FLAGS,
                launchSource = SOURCE_QUICK_SETTINGS_TILE,
            )
    }
}
