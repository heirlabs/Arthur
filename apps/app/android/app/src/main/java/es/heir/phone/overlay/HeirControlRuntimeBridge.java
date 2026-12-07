package es.heir.phone.overlay;

import es.heir.phone.HeirAgentService;
import es.heir.phone.control.HeirAccessibilityService;
import es.heir.phone.control.HeirUiControlExecutor;
import ai.eliza.os.agent.AgentChannel;
import ai.eliza.os.agent.AgentService;
import android.content.Context;
import android.net.Uri;
import android.util.Log;
import java.util.concurrent.CompletableFuture;

/** Connects {@link HeirUiControlExecutor} to {@link HeirAgentService} and relays {@code AssistContent.webUri} into {@link HeirAccessibilityService}. */
public final class HeirControlRuntimeBridge {
    private static final String TAG = "HeirControlBridge";
    private static final Object LOCK = new Object();

    private static HeirUiControlExecutor executor;
    private static AutoCloseable statusObserver;
    private static AutoCloseable readyObserver;

    private HeirControlRuntimeBridge() {}

    /** Attaches the native external-app control executor to the running resident agent lifecycle. */
    public static void attach(Context context) {
        if (context == null) return;
        Context appContext = context.getApplicationContext();
        synchronized (LOCK) {
            if (executor != null) return;
            HeirUiControlExecutor created = new HeirUiControlExecutor(appContext, HeirControlRuntimeBridge::dispatchNativeRequest);
            executor = created;
            readyObserver = HeirAgentService.onReady(() -> startIfAttached(created));
            statusObserver = HeirAgentService.observe(() -> {
                String state = HeirAgentService.status(appContext).optString("state", "");
                if ("running".equals(state)) {
                    startIfAttached(created);
                } else if ("stopped".equals(state) || "failed".equals(state) || "unavailable".equals(state)) {
                    created.stop();
                }
            });
            if ("running".equals(HeirAgentService.status(appContext).optString("state", ""))) {
                startIfAttached(created);
            }
        }
    }

    /** Stops the native external-app control executor and detaches lifecycle observers. */
    public static void detach() {
        HeirUiControlExecutor stopped;
        AutoCloseable status;
        AutoCloseable ready;
        synchronized (LOCK) {
            stopped = executor;
            status = statusObserver;
            ready = readyObserver;
            executor = null;
            statusObserver = null;
            readyObserver = null;
        }
        closeQuietly(ready);
        closeQuietly(status);
        if (stopped != null) {
            stopped.stop();
        }
    }

    /** Relays a verified HTTPS {@code AssistContent.webUri} captured by {@link HeirVoiceInteractionSession} into {@link HeirAccessibilityService}. */
    public static void forwardAssistWebUri(String packageName, Uri webUri) {
        if (packageName == null || packageName.isBlank()) return;
        HeirAccessibilityService.updateAssistWebUri(packageName, webUri == null ? null : webUri.toString());
    }

    private static void startIfAttached(HeirUiControlExecutor target) {
        synchronized (LOCK) {
            if (executor != target) return;
        }
        Log.i(TAG, "Starting HeirUiControlExecutor on resident agent channel");
        target.start();
    }

    private static CompletableFuture<HeirUiControlExecutor.TransportResponse> dispatchNativeRequest(
        String method,
        String path,
        byte[] body
    ) {
        return AgentService.request(method, path, body)
            .handle((AgentChannel.Response response, Throwable error) -> {
                if (error != null || response == null) {
                    return new HeirUiControlExecutor.TransportResponse(503, new byte[0]);
                }
                return new HeirUiControlExecutor.TransportResponse(response.status(), response.body());
            });
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) return;
        try {
            closeable.close();
        } catch (Exception ignored) {
        }
    }
}
