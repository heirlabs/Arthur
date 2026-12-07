package es.heir.phone;

import android.content.Context;
import java.io.IOException;

/**
 * Resolves the launcher OTA manifest URL. Release builds unconditionally use BuildConfig.HEIR_UPDATE_MANIFEST_URL;
 * debug builds allow an HTTPS override stored in SharedPreferences("heir-debug-update") under "manifestUrl".
 */
final class LauncherUpdateEndpoint {
 static final String DEBUG_PREFS = "heir-debug-update";
 static final String DEBUG_MANIFEST_URL_KEY = "manifestUrl";

 private LauncherUpdateEndpoint() {}

 static String manifestUrl(Context context) throws IOException {
  if (!BuildConfig.DEBUG) return BuildConfig.HEIR_UPDATE_MANIFEST_URL;
  String override = context.getSharedPreferences(DEBUG_PREFS, Context.MODE_PRIVATE)
   .getString(DEBUG_MANIFEST_URL_KEY, null);
  return LauncherUpdatePolicy.resolveManifestUrl(true, BuildConfig.HEIR_UPDATE_MANIFEST_URL, override);
 }
}
