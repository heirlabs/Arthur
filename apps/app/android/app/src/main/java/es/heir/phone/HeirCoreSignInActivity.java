// spec/app/account/signIn.md, "Story: Sign in with Google"
package es.heir.phone;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;
import java.lang.ref.WeakReference;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Translucent, no-history AppCompat trampoline activity hosted inside HeirCore when an interactive
 * sign-in operation (such as Credential Manager Google picker mode or browser OAuth handoff)
 * requires a live {@link AppCompatActivity} context.
 */
public final class HeirCoreSignInActivity extends AppCompatActivity {
    /** Optional sibling package name to return to foreground after sign-in settles. */
    public static final String EXTRA_CALLER_PACKAGE = "es.heir.phone.extra.CALLER_PACKAGE";
    private static final Object WAIT_LOCK = new Object();
    private static final AtomicReference<WeakReference<HeirCoreSignInActivity>> ACTIVE =
        new AtomicReference<>(new WeakReference<>(null));
    private static CompletableFuture<HeirCoreSignInActivity> pendingReady;

    /** Returns the currently live trampoline activity, or null when headless. */
    static HeirCoreSignInActivity current() {
        HeirCoreSignInActivity live = ACTIVE.get().get();
        if (live == null || live.isFinishing() || live.isDestroyed()) return null;
        return live;
    }

    /**
     * Ensures a resumed {@link HeirCoreSignInActivity} is available for interactive sign-in
     * calls initiated from headless Binder or overlay threads.
     */
    static HeirCoreSignInActivity ensureActivity(Context context, String callingPackage, long timeoutMs) {
        HeirCoreSignInActivity existing = current();
        if (existing != null) return existing;
        if (context == null || Looper.myLooper() == Looper.getMainLooper()) return null;
        CompletableFuture<HeirCoreSignInActivity> waiter;
        boolean shouldLaunch = false;
        synchronized (WAIT_LOCK) {
            HeirCoreSignInActivity raced = current();
            if (raced != null) return raced;
            if (pendingReady == null || pendingReady.isDone()) {
                pendingReady = new CompletableFuture<>();
                shouldLaunch = true;
            }
            waiter = pendingReady;
        }
        if (shouldLaunch) {
            try {
                Intent intent = new Intent(context.getApplicationContext(), HeirCoreSignInActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                if (callingPackage != null && !callingPackage.isBlank()) {
                    intent.putExtra(EXTRA_CALLER_PACKAGE, callingPackage);
                }
                context.getApplicationContext().startActivity(intent);
            } catch (RuntimeException unavailable) {
                waiter.complete(null);
                return null;
            }
        }
        try {
            return waiter.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Exception timedOut) {
            return current();
        }
    }

    /** Finishes any currently open trampoline activity cleanly on the UI thread. */
    static void finishActive() {
        HeirCoreSignInActivity live = current();
        if (live != null) {
            live.runOnUiThread(() -> {
                if (!live.isFinishing() && !live.isDestroyed()) {
                    live.finish();
                    live.overridePendingTransition(0, 0);
                }
            });
        }
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ACTIVE.set(new WeakReference<>(this));
        HeirCoreSignInHost.shared(this).onHostActivityResume();
    }

    @Override protected void onResume() {
        super.onResume();
        ACTIVE.set(new WeakReference<>(this));
        synchronized (WAIT_LOCK) {
            if (pendingReady != null && !pendingReady.isDone()) {
                pendingReady.complete(this);
            }
        }
        HeirCoreSignInHost.shared(this).onHostActivityResume();
    }

    @Override protected void onDestroy() {
        HeirCoreSignInActivity current = ACTIVE.get().get();
        if (current == this) {
            ACTIVE.set(new WeakReference<>(null));
        }
        synchronized (WAIT_LOCK) {
            if (pendingReady != null && !pendingReady.isDone()) {
                pendingReady.complete(null);
            }
        }
        super.onDestroy();
    }
}
