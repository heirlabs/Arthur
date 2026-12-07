package es.heir.phone.ipc;

import es.heir.phone.ipc.HeirSuitePolicy;
import android.content.Context;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Loads the compiled {@code heir-suite-policy.json} asset when present, falling back to {@link HeirSuitePolicy#defaults()}. */
public final class HeirSuitePolicyLoader {
    private static final String TAG = "HeirSuitePolicy";
    private static final String POLICY_ASSET = "heir-suite-policy.json";
    private static final int MAX_POLICY_BYTES = 256 * 1024;
    private static volatile HeirSuitePolicy cached;

    private HeirSuitePolicyLoader() {}

    /** Returns the cached suite policy loaded from bundled assets, or {@link HeirSuitePolicy#defaults()}. */
    public static HeirSuitePolicy load(Context context) {
        HeirSuitePolicy current = cached;
        if (current != null) return current;
        synchronized (HeirSuitePolicyLoader.class) {
            if (cached != null) return cached;
            cached = readFromAssetsOrDefault(context);
            return cached;
        }
    }

    private static HeirSuitePolicy readFromAssetsOrDefault(Context context) {
        if (context == null) return HeirSuitePolicy.defaults();
        try (InputStream in = context.getAssets().open(POLICY_ASSET)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int total = 0;
            for (int read; (read = in.read(buf)) != -1; ) {
                total += read;
                if (total > MAX_POLICY_BYTES) {
                    Log.w(TAG, "Bundled suite policy exceeded byte budget; using defaults");
                    return HeirSuitePolicy.defaults();
                }
                out.write(buf, 0, read);
            }
            return HeirSuitePolicy.fromJson(out.toString(StandardCharsets.UTF_8.name()));
        } catch (IOException | RuntimeException absent) {
            return HeirSuitePolicy.defaults();
        }
    }
}
