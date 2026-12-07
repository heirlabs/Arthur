package es.heir.phone.runtime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import es.heir.phone.ipc.HeirIpcContract;
import es.heir.phone.ipc.IHeirActionCallback;
import android.os.IBinder;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public final class HeirAgentOpenActivityTest {
    private static final class RecordingCallback implements IHeirActionCallback {
        final List<String> results = new ArrayList<>();

        @Override public void onResult(String claimId, boolean switched, String resultJson, String errorCode) {
            results.add(claimId + ":" + switched + ":" + errorCode);
        }

        @Override public IBinder asBinder() {
            return null;
        }
    }

    @Before public void setUp() {
        HeirAgentOpenActivity.clearPendingForTest();
    }

    @After public void tearDown() {
        HeirAgentOpenActivity.clearPendingForTest();
    }

    @Test public void handoffIsConsumedOnceWithinTtlAndExpiresWithCallbackError() {
        RecordingCallback activeCb = new RecordingCallback();
        String token = HeirAgentOpenActivity.storeHandoffAt(
            new HeirAgentOpenActivity.VerifiedOpen("heir://notes/1", "claim-1", 1, "n1", "{}", activeCb),
            1_000L
        );
        HeirAgentOpenActivity.VerifiedOpen consumed = HeirAgentOpenActivity.consumeHandoffAt(token, 1_500L);
        assertNotNull(consumed);
        assertEquals("claim-1", consumed.claimId());
        assertNull(HeirAgentOpenActivity.consumeHandoffAt(token, 1_600L));
        assertEquals(0, activeCb.results.size());

        RecordingCallback staleCb = new RecordingCallback();
        String expiredToken = HeirAgentOpenActivity.storeHandoffAt(
            new HeirAgentOpenActivity.VerifiedOpen("heir://notes/2", "claim-2", 2, "n2", "{}", staleCb),
            2_000L
        );
        assertNull(HeirAgentOpenActivity.consumeHandoffAt(expiredToken, 2_000L + HeirAgentOpenActivity.HANDOFF_TTL_MS + 1L));
        assertEquals(List.of("claim-2:false:" + HeirIpcContract.FAIL_BROKEN), staleCb.results);
    }

    @Test public void handoffQueueBoundsSizeAndNotifiesEvictedOldestEntry() {
        RecordingCallback firstCb = new RecordingCallback();
        String firstToken = HeirAgentOpenActivity.storeHandoffAt(
            new HeirAgentOpenActivity.VerifiedOpen("heir://notes/0", "claim-0", 0, "n0", "{}", firstCb),
            10_000L
        );
        String lastToken = null;
        for (int index = 1; index <= HeirAgentOpenActivity.MAX_PENDING_HANDOFFS; index++) {
            lastToken = HeirAgentOpenActivity.storeHandoffAt(
                new HeirAgentOpenActivity.VerifiedOpen("heir://notes/" + index, "claim-" + index, index, "n" + index, "{}", null),
                10_000L + index
            );
        }
        assertEquals(List.of("claim-0:false:" + HeirIpcContract.FAIL_BROKEN), firstCb.results);
        assertNull(HeirAgentOpenActivity.consumeHandoffAt(firstToken, 10_500L));
        HeirAgentOpenActivity.VerifiedOpen newest = HeirAgentOpenActivity.consumeHandoffAt(lastToken, 10_500L);
        assertNotNull(newest);
        assertEquals("claim-" + HeirAgentOpenActivity.MAX_PENDING_HANDOFFS, newest.claimId());
    }
}
