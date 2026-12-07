package es.heir.phone.runtime;

import es.heir.phone.ipc.HeirIpcContract;
import es.heir.phone.ipc.IHeirActionCallback;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.Log;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Signature-permission-guarded entry trampoline for {@link HeirIpcContract#ACTION_AGENT_OPEN}.
 * Verifies {@code HeirCore} caller identity and hands verified requests in-process to {@link HeirBaseActivity}.
 */
public final class HeirAgentOpenActivity extends Activity {
    private static final String TAG = "HeirThinApp";
    static final String EXTRA_INTERNAL_HANDOFF = "heir.internal.handoff";
    static final long HANDOFF_TTL_MS = 30_000L;
    static final int MAX_PENDING_HANDOFFS = 32;

    private static final Object PENDING_LOCK = new Object();
    private static final Map<String, PendingEntry> PENDING = new LinkedHashMap<>();

    private record PendingEntry(VerifiedOpen open, long createdAtMs) {}

    /** Process-private verified handoff record consumed once by {@link HeirBaseActivity}. */
    record VerifiedOpen(
        String uri,
        String claimId,
        int ticket,
        String nonce,
        String payload,
        IHeirActionCallback callback
    ) {}

    static VerifiedOpen consumeHandoff(String token) {
        return consumeHandoffAt(token, SystemClock.elapsedRealtime());
    }

    static VerifiedOpen consumeHandoffAt(String token, long nowMs) {
        List<VerifiedOpen> expired;
        PendingEntry entry = null;
        synchronized (PENDING_LOCK) {
            expired = collectExpiredLocked(nowMs);
            if (token != null && !token.isEmpty()) {
                entry = PENDING.remove(token);
            }
        }
        notifyRejected(expired, HeirIpcContract.FAIL_BROKEN);
        if (entry == null) return null;
        if (nowMs - entry.createdAtMs() > HANDOFF_TTL_MS) {
            notifyCallback(entry.open().callback(), entry.open().claimId(), HeirIpcContract.FAIL_BROKEN);
            return null;
        }
        return entry.open();
    }

    static String storeHandoffAt(VerifiedOpen open, long nowMs) {
        String token = UUID.randomUUID().toString();
        List<VerifiedOpen> evicted;
        synchronized (PENDING_LOCK) {
            evicted = collectExpiredLocked(nowMs);
            while (PENDING.size() >= MAX_PENDING_HANDOFFS) {
                Iterator<Map.Entry<String, PendingEntry>> it = PENDING.entrySet().iterator();
                if (!it.hasNext()) break;
                Map.Entry<String, PendingEntry> oldest = it.next();
                it.remove();
                evicted.add(oldest.getValue().open());
            }
            PENDING.put(token, new PendingEntry(open, nowMs));
        }
        notifyRejected(evicted, HeirIpcContract.FAIL_BROKEN);
        return token;
    }

    static void clearPendingForTest() {
        synchronized (PENDING_LOCK) {
            PENDING.clear();
        }
    }

    private static VerifiedOpen removeHandoff(String token) {
        if (token == null || token.isEmpty()) return null;
        synchronized (PENDING_LOCK) {
            PendingEntry removed = PENDING.remove(token);
            return removed == null ? null : removed.open();
        }
    }

    private static List<VerifiedOpen> collectExpiredLocked(long nowMs) {
        List<VerifiedOpen> expired = new ArrayList<>();
        Iterator<Map.Entry<String, PendingEntry>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, PendingEntry> entry = it.next();
            if (nowMs - entry.getValue().createdAtMs() > HANDOFF_TTL_MS) {
                it.remove();
                expired.add(entry.getValue().open());
            }
        }
        return expired;
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            handleIncoming(getIntent());
        } finally {
            finish();
        }
    }

    private void handleIncoming(Intent incoming) {
        if (incoming == null || !HeirIpcContract.ACTION_AGENT_OPEN.equals(incoming.getAction())) return;
        String claimId = incoming.getStringExtra(HeirIpcContract.EXTRA_CLAIM_ID);
        if (!isVerifiedCoreCaller()) {
            Log.w(TAG, "event=agent_open_rejected component=trampoline reason=unverified_caller");
            rejectCallback(incoming.getExtras(), claimId, HeirIpcContract.FAIL_UNAUTHORIZED);
            return;
        }
        String payload = incoming.getStringExtra(HeirIpcContract.EXTRA_PAYLOAD);
        if (payload != null && payload.getBytes(StandardCharsets.UTF_8).length > HeirIpcContract.MAX_INTENT_PAYLOAD_BYTES) {
            Log.w(TAG, "event=agent_open_rejected component=trampoline reason=payload_too_large");
            rejectCallback(incoming.getExtras(), claimId, HeirIpcContract.FAIL_TOO_LARGE);
            return;
        }
        IHeirActionCallback callback = extractCallback(incoming.getExtras());
        Uri data = incoming.getData();
        String token = storeHandoffAt(
            new VerifiedOpen(
                data == null ? null : data.toString(),
                claimId,
                incoming.getIntExtra(HeirIpcContract.EXTRA_TICKET, 0),
                incoming.getStringExtra(HeirIpcContract.EXTRA_NONCE),
                payload,
                callback
            ),
            SystemClock.elapsedRealtime()
        );
        Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (launch == null) {
            removeHandoff(token);
            rejectCallback(incoming.getExtras(), claimId, HeirIpcContract.FAIL_NOT_READY);
            return;
        }
        launch.setAction(HeirIpcContract.ACTION_AGENT_OPEN);
        launch.setData(data);
        launch.putExtra(EXTRA_INTERNAL_HANDOFF, token);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            startActivity(launch);
        } catch (RuntimeException unavailable) {
            removeHandoff(token);
            rejectCallback(incoming.getExtras(), claimId, HeirIpcContract.FAIL_BROKEN);
        }
    }

    private boolean isVerifiedCoreCaller() {
        if (!HeirIpcContract.hasSameSignatureAsCore(this)) return false;
        if (Build.VERSION.SDK_INT >= 34) {
            String launchedFrom = getLaunchedFromPackage();
            return HeirIpcContract.CORE_PACKAGE.equals(launchedFrom);
        }
        return true;
    }

    private static IHeirActionCallback extractCallback(Bundle extras) {
        if (extras == null) return null;
        IBinder binder = extras.getBinder(HeirIpcContract.EXTRA_CALLBACK);
        return binder == null ? null : IHeirActionCallback.Stub.asInterface(binder);
    }

    private static void rejectCallback(Bundle extras, String claimId, String errorCode) {
        notifyCallback(extractCallback(extras), claimId, errorCode);
    }

    private static void notifyRejected(List<VerifiedOpen> entries, String errorCode) {
        for (VerifiedOpen entry : entries) {
            notifyCallback(entry.callback(), entry.claimId(), errorCode);
        }
    }

    private static void notifyCallback(IHeirActionCallback callback, String claimId, String errorCode) {
        if (callback == null) return;
        try {
            callback.onResult(claimId == null ? "" : claimId, false, null, errorCode);
        } catch (RemoteException ignored) {
        }
    }
}
