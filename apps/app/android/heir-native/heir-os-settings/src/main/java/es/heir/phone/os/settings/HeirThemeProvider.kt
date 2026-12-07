package es.heir.phone.os.settings

import es.heir.phone.nativeipc.AndroidSettingsPreferenceStore
import es.heir.phone.nativeipc.SettingsPreferenceStore
import es.heir.phone.nativeui.theme.HeirThemeContract
import es.heir.phone.nativeui.theme.HeirThemeMode
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/**
 * Read-only ContentProvider exposing the active [HeirThemeMode] directly from
 * `heir_os_settings_prefs` so standalone native Heir APKs stay synchronized with
 * Heir OS Settings without duplicating theme storage.
 */
class HeirThemeProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        if (!HeirThemeContract.matchesActiveThemePath(uri.path)) return null
        val ctx = context ?: return null
        val mode = runCatching {
            resolvePersistedThemeMode(AndroidSettingsPreferenceStore(ctx))
        }.getOrDefault(HeirThemeMode.Default)

        val columns = resolveProjection(projection)
        val row = buildRowValues(columns, mode)
        return MatrixCursor(columns, 1).apply {
            addRow(row)
            val notifyUri = HeirThemeContract.ACTIVE_THEME_URI
            if (notifyUri != null) {
                setNotificationUri(ctx.contentResolver, notifyUri)
            }
        }
    }

    override fun getType(uri: Uri): String? =
        if (HeirThemeContract.matchesActiveThemePath(uri.path)) {
            HeirThemeContract.MIME_TYPE_ACTIVE_THEME
        } else {
            null
        }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        throw UnsupportedOperationException("HeirThemeProvider is read-only")
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        throw UnsupportedOperationException("HeirThemeProvider is read-only")
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        throw UnsupportedOperationException("HeirThemeProvider is read-only")
    }

    companion object {
        fun resolvePersistedThemeMode(prefs: SettingsPreferenceStore): HeirThemeMode {
            val rawId = prefs.getString(SettingsPreferenceStore.KEY_THEME_MODE, HeirThemeMode.Default.id)
            return HeirThemeContract.parseThemeMode(rawId, HeirThemeMode.Default)
        }

        fun resolveProjection(projection: Array<out String>?): Array<String> =
            if (projection.isNullOrEmpty()) {
                arrayOf(HeirThemeContract.COLUMN_THEME_MODE)
            } else {
                Array(projection.size) { index -> projection[index] }
            }

        fun buildRowValues(columns: Array<String>, mode: HeirThemeMode): Array<Any?> =
            Array(columns.size) { index ->
                if (columns[index] == HeirThemeContract.COLUMN_THEME_MODE) mode.id else null
            }
    }
}
