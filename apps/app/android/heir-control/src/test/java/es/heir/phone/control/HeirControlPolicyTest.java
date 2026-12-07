// spec/app/control/index.md, "Story: Enforce formal safety guarantees over external app control"
package es.heir.phone.control;

import android.text.InputType;
import android.view.Display;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;
import org.junit.Test;

/** Pure JVM verification tests for HeirControlPolicy and HeirUiControlExecutor safety rules. */
public final class HeirControlPolicyTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    /** Verify blocked packages, Play Store billing activities, HTTPS URLs, screen protection, and keycode allowlists. */
    @Test
    public void testPolicyRules() {
        check(HeirControlPolicy.isBlockedTarget("com.android.permissioncontroller", null), "permissioncontroller must be blocked");
        check(HeirControlPolicy.isBlockedTarget("com.android.packageinstaller", null), "packageinstaller must be blocked");
        check(HeirControlPolicy.isBlockedTarget("com.android.settings", null), "settings must be blocked");
        for (String target : List.of("es.heir.phone.native.assistant", "es.heir.phone.os.overlay", "es.heir.phone.os.settings")) {
            check(HeirControlPolicy.isBlockedTarget(target, null), target + " must be blocked");
        }
        check(HeirControlPolicy.isBlockedTarget("proton.android.pass", null), "password managers must be blocked");
        check(HeirControlPolicy.isBlockedTarget("es.heir.phone", null), "Heir approval host must be blocked");
        check(HeirControlPolicy.isBlockedTarget("es.heir.phone.wallet", null), "Heir wallet must be blocked");
        check(HeirControlPolicy.isBlockedTarget("es.heir.phone.calendar", null), "Heir apps that reach approvals must be blocked");
        check(HeirControlPolicy.isBlockedTarget("es.heir.phone.workflows", null), "Heir apps that reach approvals must be blocked");
        check(!HeirControlPolicy.isBlockedTarget("es.heir.phone.notes", null), "Heir apps without approvals allowed");
        check(HeirControlPolicy.isBlockedTarget("com.android.vending", "com.google.android.finsky.billing.PurchaseActivity"), "Play billing must be blocked");
        check(!HeirControlPolicy.isBlockedTarget("com.android.vending", "com.google.android.finsky.activities.MainActivity"), "Play browse allowed");
        check(!HeirControlPolicy.isBlockedTarget("org.mozilla.firefox", "org.mozilla.fenix.HomeActivity"), "Firefox allowed");

        check(HeirControlPolicy.isValidHttpsUrl("https://example.org/docs"), "HTTPS URL allowed");
        check(!HeirControlPolicy.isValidHttpsUrl("http://example.org"), "HTTP URL refused");
        check(!HeirControlPolicy.isValidHttpsUrl("javascript:alert(1)"), "javascript scheme refused");
        check(!HeirControlPolicy.isValidHttpsUrl("https://user:pass@example.org"), "userinfo URL refused");

        check(HeirControlPolicy.isFirefoxPackage("org.mozilla.firefox"), "Firefox detected");
        check(HeirControlPolicy.isPrivateBrowserWindow("org.mozilla.firefox", "Private Browsing", false), "Firefox private title detected");
        check(HeirControlPolicy.isPrivateBrowserWindow("org.mozilla.firefox", "Firefox", true), "Firefox FLAG_SECURE private detected");

        check(
            HeirControlPolicy.classifyScreenProtection(true, false, true, false, false, false)
                == HeirControlPolicy.ScreenProtection.ScreenLocked,
            "keyguard lock must classify ScreenLocked"
        );
        check(
            HeirControlPolicy.classifyScreenProtection(false, false, true, true, false, false)
                == HeirControlPolicy.ScreenProtection.SecureFlag,
            "FLAG_SECURE must classify SecureFlag"
        );
        check(
            HeirControlPolicy.classifyScreenProtection(false, false, true, false, true, false)
                == HeirControlPolicy.ScreenProtection.PrivateTab,
            "private tab must classify PrivateTab"
        );
        check(
            HeirControlPolicy.classifyScreenProtection(false, false, true, false, false, true)
                == HeirControlPolicy.ScreenProtection.SensitiveView,
            "sensitive focused input must classify SensitiveView"
        );
        check(
            HeirControlPolicy.classifyScreenProtection(false, false, true, false, false, false)
                == HeirControlPolicy.ScreenProtection.ScreenClear,
            "clear unlocked screen must classify ScreenClear"
        );
        check(
            "".equals(HeirAccessibilityService.resolveNextActivity("com.android.vending", "org.mozilla.firefox", "PurchaseActivity", null)),
            "package transition without class name must clear stale activeActivity"
        );
        check(
            "HomeActivity".equals(HeirAccessibilityService.resolveNextActivity("org.mozilla.firefox", "org.mozilla.firefox", "HomeActivity", null)),
            "same-package event without class name preserves activeActivity"
        );
        check(
            "SettingsActivity".equals(HeirAccessibilityService.resolveNextActivity("org.mozilla.firefox", "com.android.settings", "HomeActivity", "SettingsActivity")),
            "explicit class name updates activeActivity"
        );
        check(
            HeirAccessibilityService.shouldEmitNode(false, false, true, false),
            "interactive descendants must emit even if visibility lags during window transition"
        );
        check(
            HeirAccessibilityService.shouldEmitNode(false, false, false, true),
            "text descendants must emit even if visibility lags during window transition"
        );
        check(
            !HeirAccessibilityService.shouldEmitNode(false, true, false, false),
            "invisible empty containers must not emit noise while remaining traversable"
        );
        check(
            HeirAccessibilityService.shouldRetryEmptyObservation("com.android.chrome", "FirstRunActivity", "com.android.chrome", 0, 1_000L, 1_450L),
            "empty observation for AllowedApp must retry after 400ms"
        );
        check(
            !HeirAccessibilityService.shouldRetryEmptyObservation("com.android.chrome", "FirstRunActivity", "com.android.chrome", 0, 1_000L, 1_200L),
            "empty observation retry must stay rate-limited under 400ms"
        );
        check(
            !HeirAccessibilityService.shouldRetryEmptyObservation("com.android.chrome", "FirstRunActivity", "com.android.chrome", 8, 1_000L, 2_000L),
            "populated observation for current package must not retry"
        );
        check(
            HeirAccessibilityService.shouldRetryEmptyObservation("com.android.chrome", "FirstRunActivity", "com.google.android.apps.nexuslauncher", 12, 1_000L, 1_500L),
            "stale package observation must retry once activePackage switches to AllowedApp"
        );
        check(
            !HeirAccessibilityService.shouldRetryEmptyObservation("com.android.settings", "Settings", "com.android.settings", 0, 1_000L, 2_000L),
            "blocked packages must not trigger content-change retry captures"
        );

        check(!HeirControlPolicy.isScreenshotAllowed(1_000L, 1_500L, false), "Tier-1 screenshot must throttle under 1100ms");
        check(HeirControlPolicy.isScreenshotAllowed(1_000L, 2_200L, false), "Tier-1 screenshot allowed after 1100ms");
        check(HeirControlPolicy.isScreenshotAllowed(1_000L, 1_050L, true), "Tier-2 screenshot unthrottled");

        check(HeirControlPolicy.resolveAllowlistedKeyCode("ENTER") > 0, "ENTER allowlisted");
        check(HeirControlPolicy.resolveAllowlistedKeyCode("POWER") < 0, "POWER refused");
        check(!HeirControlPolicy.requiresSnapshot("app_open_url"), "app_open_url needs no prior snapshot");
        check(HeirControlPolicy.requiresSnapshot("ui_click"), "ui_click requires live snapshot");

        check(HeirAccessibilityService.didDirectSetTextApply(true, "hello", "hello"), "matching refreshed text accepts direct ACTION_SET_TEXT");
        check(!HeirAccessibilityService.didDirectSetTextApply(true, "hello", "stale"), "mismatched refreshed text triggers clipboard fallback on all packages");
        check(!HeirAccessibilityService.didDirectSetTextApply(true, "hello", null), "null refreshed text triggers clipboard fallback");
        check(!HeirAccessibilityService.didDirectSetTextApply(false, "hello", "hello"), "failed direct ACTION_SET_TEXT triggers clipboard fallback");

        check(HeirUiControlExecutor.shouldUseTier1ImeEnter(true, false, 35), "Tier-1 submit uses ACTION_IME_ENTER on API 30+");
        check(!HeirUiControlExecutor.shouldUseTier1ImeEnter(true, true, 35), "Tier-2 privileged inject bypasses Tier-1 IME enter");
        check(!HeirUiControlExecutor.shouldUseTier1ImeEnter(false, false, 35), "non-submit does not invoke IME enter");
        check(!HeirUiControlExecutor.shouldUseTier1ImeEnter(true, false, 29), "pre-API-30 skips ACTION_IME_ENTER");

        check(HeirUiControlExecutor.shouldRefreshPostActuation("ui_click"), "ui_click triggers post-actuation observation");
        check(HeirUiControlExecutor.shouldRefreshPostActuation("ui_set_text"), "ui_set_text triggers post-actuation observation");
        check(HeirUiControlExecutor.shouldRefreshPostActuation("app_open_url"), "app_open_url triggers post-actuation observation");
        check(HeirUiControlExecutor.shouldRefreshPostActuation("app_launch_package"), "app_launch_package triggers post-actuation observation");
        check(!HeirUiControlExecutor.shouldRefreshPostActuation("ui_read_tree"), "ui_read_tree already observes and skips duplicate refresh");
        check(!HeirUiControlExecutor.shouldRefreshPostActuation("ui_capture_screen"), "ui_capture_screen already observes and skips duplicate refresh");
        check(!HeirUiControlExecutor.shouldRefreshPostActuation("app_functions_discover"), "app_functions_discover skips UI refresh");
    }

    /** Verify executor refuses blocked packages, stale snapshots, and non-privileged key injection cleanly. */
    @Test
    public void testExecutorRefusals() throws Exception {
        List<String> postedPaths = new ArrayList<>();
        HeirUiControlExecutor.NativeAgentTransport transport = (method, path, body) -> {
            postedPaths.add(method + " " + path);
            if ("GET".equals(method) && "/api/heir-control/next".equals(path)) {
                String json = "{\"op\":{\"opId\":7,\"boundSnapId\":1,\"expectedPackage\":\"org.mozilla.firefox\",\"op\":{\"type\":\"ui_click\",\"snapshotId\":1,\"expectedPackage\":\"org.mozilla.firefox\",\"nodeId\":\"n1\"}}}";
                return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, json.getBytes(StandardCharsets.UTF_8)));
            }
            return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, "{}".getBytes(StandardCharsets.UTF_8)));
        };
        HeirUiControlExecutor executor = new HeirUiControlExecutor(null, transport);
        check(executor.currentTier() == HeirControlPolicy.ControlTier.TierNone, "disconnected service is TierNone");

        HeirUiControlExecutor.StepOutcome blocked = executor.executeOperation(
            new JSONObject().put("type", "app_launch_package").put("packageName", "com.android.settings"),
            0,
            "com.android.settings"
        );
        check("refused".equals(blocked.outcome) && "BLOCKED_PACKAGE".equals(blocked.refusalCode), "blocked package refused");

        HeirUiControlExecutor.StepOutcome stale = executor.executeOperation(
            new JSONObject().put("type", "ui_click").put("snapshotId", 1).put("expectedPackage", "org.mozilla.firefox").put("nodeId", "n1"),
            1,
            "org.mozilla.firefox"
        );
        check("refused".equals(stale.outcome) && "STALE_SNAPSHOT".equals(stale.refusalCode), "stale snapshot refused");

        HeirUiControlExecutor.StepOutcome openUrlUnleased = executor.executeOperation(
            new JSONObject().put("type", "app_open_url").put("url", "https://example.org"),
            0,
            ""
        );
        check("refused".equals(openUrlUnleased.outcome) && "BLOCKED_PACKAGE".equals(openUrlUnleased.refusalCode), "open_url without leased package refused");

        HeirUiControlExecutor.StepOutcome openUrlMismatch = executor.executeOperation(
            new JSONObject().put("type", "app_open_url").put("url", "https://example.org").put("packageName", "com.android.chrome"),
            0,
            "org.mozilla.firefox"
        );
        check("refused".equals(openUrlMismatch.outcome) && "PACKAGE_MISMATCH".equals(openUrlMismatch.refusalCode), "open_url mismatched package refused");

        HeirUiControlExecutor.StepOutcome openUrlDefaultedNoContext = executor.executeOperation(
            new JSONObject().put("type", "app_open_url").put("url", "https://example.org"),
            0,
            "org.mozilla.firefox"
        );
        check("refused".equals(openUrlDefaultedNoContext.outcome) && "CONTEXT_UNAVAILABLE".equals(openUrlDefaultedNoContext.refusalCode), "open_url defaults targetPkg to expectedPackage");

        executor.pollOnce();
        check(postedPaths.contains("GET /api/heir-control/next"), "executor polled next route");
        check(postedPaths.contains("POST /api/heir-control/receipt"), "executor posted refusal receipt");
    }

    /** Verify runtime exceptions always emit a refused receipt, opIds never execute twice, and worker shuts down cleanly. */
    @Test
    public void testExecutorExceptionReceiptDeduplicationAndLifecycle() throws Exception {
        List<JSONObject> receipts = new ArrayList<>();
        AtomicInteger receiptAttempts = new AtomicInteger(0);
        AtomicInteger execCount = new AtomicInteger(0);

        HeirUiControlExecutor.NativeAgentTransport retryTransport = (method, path, body) -> {
            if ("GET".equals(method) && "/api/heir-control/next".equals(path)) {
                String json = "{\"op\":{\"opId\":99,\"boundSnapId\":0,\"expectedPackage\":\"org.mozilla.firefox\",\"op\":{\"type\":\"app_open_url\",\"url\":\"https://example.org\"}}}";
                return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, json.getBytes(StandardCharsets.UTF_8)));
            }
            if ("POST".equals(method) && "/api/heir-control/receipt".equals(path)) {
                int attempt = receiptAttempts.incrementAndGet();
                try {
                    receipts.add(new JSONObject(new String(body, StandardCharsets.UTF_8)));
                } catch (Exception failed) {
                    throw new RuntimeException(failed);
                }
                int status = attempt == 1 ? 503 : 200;
                return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(status, "{}".getBytes(StandardCharsets.UTF_8)));
            }
            return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, "{}".getBytes(StandardCharsets.UTF_8)));
        };

        HeirUiControlExecutor dedupExecutor = new HeirUiControlExecutor(null, retryTransport, (op, snapId, expectedPkg) -> {
            execCount.incrementAndGet();
            return new HeirUiControlExecutor.StepOutcome("done", null, null);
        });
        dedupExecutor.pollOnce();
        dedupExecutor.pollOnce();
        check(execCount.get() == 1, "transient receipt failure must not execute the same opId twice");
        check(receipts.size() == 2, "second poll must retry posting the cached receipt");
        check(receipts.get(0).getInt("opId") == 99 && "done".equals(receipts.get(0).getString("outcome")), "first receipt carries opId and outcome");
        check(receipts.get(1).getInt("opId") == 99 && "done".equals(receipts.get(1).getString("outcome")), "retried receipt matches cached outcome");

        List<JSONObject> errorReceipts = new ArrayList<>();
        HeirUiControlExecutor.NativeAgentTransport crashTransport = (method, path, body) -> {
            if ("GET".equals(method) && "/api/heir-control/next".equals(path)) {
                String json = "{\"op\":{\"opId\":100,\"boundSnapId\":0,\"expectedPackage\":\"org.mozilla.firefox\",\"op\":{\"type\":\"app_launch_package\",\"packageName\":\"org.mozilla.firefox\"}}}";
                return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, json.getBytes(StandardCharsets.UTF_8)));
            }
            if ("POST".equals(method) && "/api/heir-control/receipt".equals(path)) {
                try {
                    errorReceipts.add(new JSONObject(new String(body, StandardCharsets.UTF_8)));
                } catch (Exception failed) {
                    throw new RuntimeException(failed);
                }
            }
            return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, "{}".getBytes(StandardCharsets.UTF_8)));
        };

        HeirUiControlExecutor crashExecutor = new HeirUiControlExecutor(null, crashTransport, (op, snapId, expectedPkg) -> {
            throw new SecurityException("denied");
        });
        crashExecutor.pollOnce();
        check(errorReceipts.size() == 1, "uncaught RuntimeException must still emit a refused receipt");
        check("refused".equals(errorReceipts.get(0).getString("outcome")), "exception receipt outcome must be refused");
        check("SECURITY_EXCEPTION".equals(errorReceipts.get(0).getString("refusalCode")), "SecurityException maps to SECURITY_EXCEPTION refusalCode");

        List<JSONObject> genericErrorReceipts = new ArrayList<>();
        HeirUiControlExecutor.NativeAgentTransport genericCrashTransport = (method, path, body) -> {
            if ("GET".equals(method) && "/api/heir-control/next".equals(path)) {
                String json = "{\"op\":{\"opId\":101,\"boundSnapId\":0,\"expectedPackage\":\"org.mozilla.firefox\",\"op\":{\"type\":\"app_launch_package\",\"packageName\":\"org.mozilla.firefox\"}}}";
                return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, json.getBytes(StandardCharsets.UTF_8)));
            }
            if ("POST".equals(method) && "/api/heir-control/receipt".equals(path)) {
                try {
                    genericErrorReceipts.add(new JSONObject(new String(body, StandardCharsets.UTF_8)));
                } catch (Exception failed) {
                    throw new RuntimeException(failed);
                }
            }
            return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, "{}".getBytes(StandardCharsets.UTF_8)));
        };
        HeirUiControlExecutor genericCrashExecutor = new HeirUiControlExecutor(null, genericCrashTransport, (op, snapId, expectedPkg) -> {
            throw new IllegalStateException("boom");
        });
        genericCrashExecutor.pollOnce();
        check(genericErrorReceipts.size() == 1, "generic RuntimeException emits refused receipt");
        check("EXECUTION_FAILED".equals(genericErrorReceipts.get(0).getString("refusalCode")), "generic RuntimeException maps to EXECUTION_FAILED");

        dedupExecutor.start();
        dedupExecutor.stop();
        dedupExecutor.pollOnce();
        check(execCount.get() == 2, "stopping executor clears opId dedup cache for a fresh session");
        dedupExecutor.start();
        dedupExecutor.shutdown();
    }

    /** Verify startup observation push, post-actuation snapshot receipts, and non-blocking interrupt dispatch. */
    @Test
    public void testStartupPushPostActuationSnapshotAndDedicatedInterruptWorker() throws Exception {
        CountDownLatch startupObserved = new CountDownLatch(1);
        HeirUiControlExecutor startupExecutor = new HeirUiControlExecutor(
            null,
            (method, path, body) -> CompletableFuture.completedFuture(
                new HeirUiControlExecutor.TransportResponse(200, "{\"op\":null}".getBytes(StandardCharsets.UTF_8))
            ),
            (op, snapId, expectedPkg) -> new HeirUiControlExecutor.StepOutcome("done", null, null),
            (includeNonInteractive, maxNodes, shot) -> {
                startupObserved.countDown();
                return 1;
            },
            () -> true,
            0L
        );
        try {
            startupExecutor.start();
            check(startupObserved.await(2, TimeUnit.SECONDS), "start() must immediately push an observation when accessibility is already live");
        } finally {
            startupExecutor.stop();
        }

        List<JSONObject> postSnapReceipts = new ArrayList<>();
        AtomicInteger pushCount = new AtomicInteger(0);
        AtomicInteger nextSnap = new AtomicInteger(10);
        HeirUiControlExecutor.NativeAgentTransport clickTransport = (method, path, body) -> {
            if ("GET".equals(method) && "/api/heir-control/next".equals(path)) {
                String json = "{\"op\":{\"opId\":201,\"boundSnapId\":10,\"expectedPackage\":\"org.mozilla.firefox\",\"op\":{\"type\":\"ui_click\",\"snapshotId\":10,\"expectedPackage\":\"org.mozilla.firefox\",\"nodeId\":\"w1_n0\"}}}";
                return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, json.getBytes(StandardCharsets.UTF_8)));
            }
            if ("POST".equals(method) && "/api/heir-control/receipt".equals(path)) {
                try {
                    postSnapReceipts.add(new JSONObject(new String(body, StandardCharsets.UTF_8)));
                } catch (Exception failed) {
                    throw new RuntimeException(failed);
                }
            }
            return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, "{}".getBytes(StandardCharsets.UTF_8)));
        };
        HeirUiControlExecutor postSnapExecutor = new HeirUiControlExecutor(
            null,
            clickTransport,
            (op, snapId, expectedPkg) -> new HeirUiControlExecutor.StepOutcome("done", null, null),
            (includeNonInteractive, maxNodes, shot) -> {
                pushCount.incrementAndGet();
                return nextSnap.incrementAndGet();
            },
            () -> true,
            0L
        );
        postSnapExecutor.pollOnce();
        check(pushCount.get() == 1, "completed ui_click must trigger one post-actuation observation");
        check(postSnapReceipts.size() == 1, "completed ui_click must post receipt");
        check(postSnapReceipts.get(0).getInt("postSnapshotId") == 11, "receipt must include refreshed postSnapshotId");

        List<JSONObject> refusedReceipts = new ArrayList<>();
        AtomicInteger refusedPushCount = new AtomicInteger(0);
        HeirUiControlExecutor refusedExecutor = new HeirUiControlExecutor(
            null,
            (method, path, body) -> {
                if ("GET".equals(method) && "/api/heir-control/next".equals(path)) {
                    String json = "{\"op\":{\"opId\":202,\"boundSnapId\":10,\"expectedPackage\":\"org.mozilla.firefox\",\"op\":{\"type\":\"ui_click\",\"snapshotId\":10,\"expectedPackage\":\"org.mozilla.firefox\",\"nodeId\":\"w1_n0\"}}}";
                    return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, json.getBytes(StandardCharsets.UTF_8)));
                }
                if ("POST".equals(method) && "/api/heir-control/receipt".equals(path)) {
                    try {
                        refusedReceipts.add(new JSONObject(new String(body, StandardCharsets.UTF_8)));
                    } catch (Exception failed) {
                        throw new RuntimeException(failed);
                    }
                }
                return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, "{}".getBytes(StandardCharsets.UTF_8)));
            },
            (op, snapId, expectedPkg) -> new HeirUiControlExecutor.StepOutcome("refused", "NODE_CLICK_FAILED", null),
            (includeNonInteractive, maxNodes, shot) -> {
                refusedPushCount.incrementAndGet();
                return 99;
            },
            () -> true,
            0L
        );
        refusedExecutor.pollOnce();
        check(refusedPushCount.get() == 0, "refused ui_click must not run post-actuation observation");
        check(refusedReceipts.size() == 1 && !refusedReceipts.get(0).has("postSnapshotId"), "refused receipt omits postSnapshotId");

        CountDownLatch workerBlocked = new CountDownLatch(1);
        CountDownLatch releaseWorker = new CountDownLatch(1);
        CountDownLatch interruptPosted = new CountDownLatch(1);
        HeirUiControlExecutor interruptExecutor = new HeirUiControlExecutor(
            null,
            (method, path, body) -> {
                if ("GET".equals(method) && "/api/heir-control/next".equals(path)) {
                    workerBlocked.countDown();
                    return CompletableFuture.supplyAsync(() -> {
                        try {
                            releaseWorker.await(3, TimeUnit.SECONDS);
                        } catch (InterruptedException ignored) {
                            Thread.currentThread().interrupt();
                        }
                        return new HeirUiControlExecutor.TransportResponse(200, "{\"op\":null}".getBytes(StandardCharsets.UTF_8));
                    });
                }
                if ("POST".equals(method) && "/api/heir-control/interrupt".equals(path)) {
                    interruptPosted.countDown();
                }
                return CompletableFuture.completedFuture(new HeirUiControlExecutor.TransportResponse(200, "{}".getBytes(StandardCharsets.UTF_8)));
            },
            null,
            (includeNonInteractive, maxNodes, shot) -> 0,
            () -> true,
            0L
        );
        try {
            interruptExecutor.start();
            check(workerBlocked.await(2, TimeUnit.SECONDS), "poll worker entered blocked transport request");
            interruptExecutor.onPhysicalPreemption("org.mozilla.firefox");
            check(interruptPosted.await(500, TimeUnit.MILLISECONDS), "interrupt must fire immediately on dedicated thread while poll worker is blocked");
        } finally {
            releaseWorker.countDown();
            interruptExecutor.stop();
        }
    }

    /** Verify disconnected TierNone does not poll `/api/heir-control/next` until a control service connects, and halts polling on disconnect. */
    @Test
    public void testIdleTierNoneSkipsPollingUntilConnected() throws Exception {
        AtomicBoolean live = new AtomicBoolean(false);
        AtomicInteger pollCount = new AtomicInteger(0);
        CountDownLatch connectedPoll = new CountDownLatch(1);
        CountDownLatch connectedPush = new CountDownLatch(1);
        CountDownLatch disableInterrupt = new CountDownLatch(1);
        HeirUiControlExecutor executor = new HeirUiControlExecutor(
            null,
            (method, path, body) -> {
                if ("GET".equals(method) && "/api/heir-control/next".equals(path)) {
                    pollCount.incrementAndGet();
                    connectedPoll.countDown();
                }
                if ("POST".equals(method) && "/api/heir-control/interrupt".equals(path)) {
                    disableInterrupt.countDown();
                }
                return CompletableFuture.completedFuture(
                    new HeirUiControlExecutor.TransportResponse(200, "{\"op\":null}".getBytes(StandardCharsets.UTF_8))
                );
            },
            null,
            (includeNonInteractive, maxNodes, shot) -> {
                connectedPush.countDown();
                return 1;
            },
            live::get,
            0L
        );
        try {
            executor.start();
            check(!connectedPoll.await(650, TimeUnit.MILLISECONDS), "disconnected TierNone must not poll /api/heir-control/next");
            check(pollCount.get() == 0, "idle poll count must remain zero while disconnected");

            live.set(true);
            executor.onServiceStateChanged(true);
            check(connectedPush.await(2, TimeUnit.SECONDS), "connecting service must push an observation");
            check(connectedPoll.await(2, TimeUnit.SECONDS), "connecting service must wake polling");

            live.set(false);
            executor.onServiceStateChanged(false);
            check(disableInterrupt.await(2, TimeUnit.SECONDS), "disconnecting service must emit service_disabled interrupt");
            int pollsAfterDisconnect = pollCount.get();
            Thread.sleep(650);
            check(pollCount.get() == pollsAfterDisconnect, "polling must stay stopped after service disconnects");
        } finally {
            executor.stop();
        }
    }

    @Test
    public void testSensitiveFieldRedactionPrivateBrowsersAndActivityRetention() {
        for (String securityPkg : List.of(
            "com.android.credentialmanager",
            "com.android.vpndialogs",
            "com.android.certinstaller",
            "com.android.keychain",
            "com.android.managedprovisioning",
            "com.azure.authenticator",
            "com.yubico.yubioath",
            "com.beemdevelopment.aegis",
            "com.lastpass.lpandroid",
            "com.dashlane",
            "com.nordpass.android.app.password.manager",
            "org.keepassxc.android"
        )) {
            check(HeirControlPolicy.isBlockedTarget(securityPkg, null), securityPkg + " must be hard-blocked");
        }
        check(
            HeirControlPolicy.isSystemSecurityOverlayPackage("com.android.credentialmanager"),
            "credentialmanager must register as a system security overlay"
        );
        check(
            HeirControlPolicy.isBlockedTarget("com.android.vending", "com.google.android.finsky.billing.purchaseactivity"),
            "Play billing activity check must be case-insensitive"
        );
        check(
            HeirControlPolicy.isBlockedTarget("com.google.android.gms", "com.google.android.gms.auth.uiflows.ConsentActivity"),
            "GMS auth activity check must be case-insensitive"
        );

        check(HeirControlPolicy.isPrivateBrowserWindow("com.android.chrome", "New Incognito tab", false), "Chrome Incognito detected");
        check(HeirControlPolicy.isPrivateBrowserWindow("com.android.chrome", "Chrome", true), "Chrome FLAG_SECURE detected");
        check(HeirControlPolicy.isPrivateBrowserWindow("com.microsoft.emmx", "InPrivate browsing", false), "Edge InPrivate detected");
        check(HeirControlPolicy.isPrivateBrowserWindow("com.sec.android.app.sbrowser", "Secret mode", false), "Samsung Secret mode detected");
        check(HeirControlPolicy.isPrivateBrowserWindow("com.brave.browser", "Private tab", false), "Brave Private tab detected");
        check(!HeirControlPolicy.isPrivateBrowserWindow("com.android.chrome", "Example Domain", false), "Regular Chrome tab remains clear");
        check(!HeirControlPolicy.isPrivateBrowserWindow("com.example.reader", "Incognito novel", false), "Non-browser title does not trigger private browser");

        int visiblePassword = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;
        int webPassword = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
        int numericPin = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        int plainText = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_NORMAL;
        check(HeirControlPolicy.isSensitiveInputType(visiblePassword), "visible password inputType is sensitive");
        check(HeirControlPolicy.isSensitiveInputType(webPassword), "web password inputType is sensitive");
        check(HeirControlPolicy.isSensitiveInputType(numericPin), "numeric PIN inputType is sensitive");
        check(!HeirControlPolicy.isSensitiveInputType(plainText), "plain text inputType is not sensitive");

        check(HeirControlPolicy.isSensitiveField(false, false, visiblePassword, true, null, null, null), "revealed password redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.bank:id/otpInput", null, null), "camelCase OTP resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.shop:id/card_cvv", null, null), "CVV resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.bank:id/pin", null, null), "PIN resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, null, "Enter 6-digit verification code", null), "OTP hint redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, null, "Card number", null), "card number hint redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, null, null, "Recovery phrase"), "recovery phrase description redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, null, "Enter 2FA code", null), "uppercase 2FA hint redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, null, null, "2FA token"), "uppercase 2FA description redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.auth:id/2FA_code", null, null), "uppercase 2FA resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, false, "com.auth:id/2FA_code", null, null), "read-only uppercase 2FA resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.auth:id/2FAInput", null, null), "2FAInput camelCase resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.auth:id/user2FAInput", null, null), "user2FAInput camelCase resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.bank:id/userOTPField", null, null), "userOTPField acronym camelCase resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.shop:id/cardCVVInput", null, null), "cardCVVInput acronym camelCase resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.bank:id/enterPINCode", null, null), "enterPINCode acronym camelCase resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, false, "com.wallet:id/seed_phrase_value", null, null), "read-only seed phrase resourceId redacted");
        check(HeirControlPolicy.isSensitiveField(false, false, plainText, false, "com.auth:id/totp_code", null, null), "read-only TOTP resourceId redacted");

        check(!HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.shop:id/shipping_address", "Shipping address", null), "shipping must not match pin");
        check(!HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.app:id/pinned_search", "Search pinned notes", null), "pinned must not match pin");
        check(!HeirControlPolicy.isSensitiveField(false, false, plainText, true, "com.app:id/footprint_note", "Carbon footprint", null), "footprint must not match otp");
        check(!HeirControlPolicy.isSensitiveField(false, false, plainText, false, "com.app:id/forgot_link", null, "Forgot password?"), "non-editable auth prompt label stays readable for takeover detection");

        check(
            "com.google.android.finsky.billing.PurchaseActivity".equals(
                HeirAccessibilityService.resolveNextActivity(
                    "com.android.vending",
                    "com.android.vending",
                    "com.google.android.finsky.billing.PurchaseActivity",
                    "android.widget.FrameLayout"
                )
            ),
            "transient FrameLayout window event must not clear blocked billing activity"
        );
        check(
            "com.google.android.gms.auth.AuthActivity".equals(
                HeirAccessibilityService.resolveNextActivity(
                    "com.google.android.gms",
                    "com.google.android.gms",
                    "com.google.android.gms.auth.AuthActivity",
                    "android.view.View"
                )
            ),
            "transient View window event must not clear blocked auth activity"
        );
        check(
            "com.google.android.finsky.activities.MainActivity".equals(
                HeirAccessibilityService.resolveNextActivity(
                    "com.android.vending",
                    "com.android.vending",
                    "com.google.android.finsky.billing.PurchaseActivity",
                    "com.google.android.finsky.activities.MainActivity"
                )
            ),
            "real same-package activity transition still updates activeActivity"
        );

        HeirAccessibilityService.ForegroundTarget recoveredFromSystemUi = HeirAccessibilityService.resolveLiveForegroundTarget(
            null,
            "org.mozilla.firefox",
            "com.android.systemui",
            "com.android.systemui.clipboardoverlay.ClipboardOverlay"
        );
        check(
            "org.mozilla.firefox".equals(recoveredFromSystemUi.packageName) && recoveredFromSystemUi.activityName.isEmpty(),
            "primary app window overrides stale SystemUI clipboard activePackage"
        );
        HeirAccessibilityService.ForegroundTarget recoveredFromIme = HeirAccessibilityService.resolveLiveForegroundTarget(
            null,
            "org.mozilla.firefox",
            "com.google.android.inputmethod.latin",
            "android.inputmethodservice.SoftInputWindow"
        );
        check(
            "org.mozilla.firefox".equals(recoveredFromIme.packageName) && recoveredFromIme.activityName.isEmpty(),
            "primary app window overrides stale IME activePackage"
        );
        HeirAccessibilityService.ForegroundTarget securityOverlayWins = HeirAccessibilityService.resolveLiveForegroundTarget(
            "com.android.credentialmanager",
            "org.mozilla.firefox",
            "org.mozilla.firefox",
            ".HomeActivity"
        );
        check(
            "com.android.credentialmanager".equals(securityOverlayWins.packageName),
            "live security overlay window overrides primary app window"
        );
        HeirAccessibilityService.ForegroundTarget samePkgKeepsActivity = HeirAccessibilityService.resolveLiveForegroundTarget(
            null,
            "com.android.vending",
            "com.android.vending",
            "com.google.android.finsky.billing.PurchaseActivity"
        );
        check(
            "com.android.vending".equals(samePkgKeepsActivity.packageName)
                && "com.google.android.finsky.billing.PurchaseActivity".equals(samePkgKeepsActivity.activityName),
            "same-package primary window preserves tracked activity"
        );
        HeirAccessibilityService.ForegroundTarget fallbackTracked = HeirAccessibilityService.resolveLiveForegroundTarget(
            null,
            null,
            "org.mozilla.firefox",
            ".HomeActivity"
        );
        check(
            "org.mozilla.firefox".equals(fallbackTracked.packageName) && ".HomeActivity".equals(fallbackTracked.activityName),
            "missing window list falls back to tracked foreground package and activity"
        );
    }

    @Test
    public void testExecutorHardeningGuards() throws Exception {
        check(
            "BLOCKED_PACKAGE".equals(
                HeirUiControlExecutor.checkLiveForegroundForOp(
                    "ui_click",
                    Display.DEFAULT_DISPLAY,
                    "com.android.vending",
                    "com.android.vending",
                    "com.google.android.finsky.billing.PurchaseActivity",
                    false
                )
            ),
            "live Play Store billing transition must refuse click even before observe round-trip completes"
        );
        check(
            "STALE_SNAPSHOT".equals(
                HeirUiControlExecutor.checkLiveForegroundForOp(
                    "ui_click",
                    Display.DEFAULT_DISPLAY,
                    "org.mozilla.firefox",
                    "com.example.other",
                    ".MainActivity",
                    false
                )
            ),
            "live foreground package drift must refuse click with STALE_SNAPSHOT"
        );
        check(
            "SCREEN_PROTECTED".equals(
                HeirUiControlExecutor.checkLiveForegroundForOp(
                    "ui_click",
                    Display.DEFAULT_DISPLAY,
                    "org.mozilla.firefox",
                    "org.mozilla.firefox",
                    ".HomeActivity",
                    true
                )
            ),
            "protected foreground screen must refuse click with SCREEN_PROTECTED"
        );
        check(
            "SCREEN_PROTECTED".equals(
                HeirUiControlExecutor.checkLiveForegroundForOp(
                    "ui_capture_screen",
                    Display.DEFAULT_DISPLAY,
                    "org.mozilla.firefox",
                    "org.mozilla.firefox",
                    ".HomeActivity",
                    true
                )
            ),
            "protected foreground screen must refuse capture with SCREEN_PROTECTED"
        );
        check(
            HeirUiControlExecutor.checkLiveForegroundForOp(
                "ui_read_tree",
                Display.DEFAULT_DISPLAY,
                "org.mozilla.firefox",
                "org.mozilla.firefox",
                ".HomeActivity",
                true
            ) == null,
            "ui_read_tree stays allowed on protected screens so observation reconciles protection state"
        );
        check(
            HeirUiControlExecutor.checkLiveForegroundForOp(
                "ui_click",
                Display.DEFAULT_DISPLAY,
                "org.mozilla.firefox",
                "org.mozilla.firefox",
                ".HomeActivity",
                false
            ) == null,
            "matching allowed live foreground passes guard"
        );

        check(HeirUiControlExecutor.isValidCoordinate(0f), "zero coordinate valid");
        check(HeirUiControlExecutor.isValidCoordinate(412.5f), "positive finite coordinate valid");
        check(!HeirUiControlExecutor.isValidCoordinate(-1f), "negative coordinate refused");
        check(!HeirUiControlExecutor.isValidCoordinate(Float.NaN), "NaN coordinate refused");
        check(!HeirUiControlExecutor.isValidCoordinate(Float.POSITIVE_INFINITY), "Infinity coordinate refused");

        check(
            "INVALID_GESTURE".equals(HeirUiControlExecutor.validateGestureOp(new JSONObject().put("kind", "pinch"), Display.DEFAULT_DISPLAY)),
            "unknown gesture kind refused"
        );
        check(
            "INVALID_COORDINATES".equals(
                HeirUiControlExecutor.validateGestureOp(
                    new JSONObject().put("kind", "tap").put("startX", -5.0).put("startY", 10.0),
                    Display.DEFAULT_DISPLAY
                )
            ),
            "negative tap coordinates refused"
        );
        check(
            "INVALID_COORDINATES".equals(
                HeirUiControlExecutor.validateGestureOp(
                    new JSONObject().put("kind", "swipe").put("startX", 10.0).put("startY", 20.0),
                    Display.DEFAULT_DISPLAY
                )
            ),
            "missing swipe end coordinates refused"
        );
        check(
            "VIRTUAL_DISPLAY_GESTURE_UNSUPPORTED".equals(
                HeirUiControlExecutor.validateGestureOp(
                    new JSONObject().put("kind", "swipe").put("startX", 10.0).put("startY", 20.0).put("endX", 10.0).put("endY", 200.0),
                    10
                )
            ),
            "swipe targeting virtual display refused instead of gesturing default display"
        );
        check(
            HeirUiControlExecutor.validateGestureOp(
                new JSONObject().put("kind", "swipe").put("startX", 10.0).put("startY", 20.0).put("endX", 10.0).put("endY", 200.0),
                Display.DEFAULT_DISPLAY
            ) == null,
            "valid swipe passes validation"
        );

        check(
            HeirUiControlExecutor.isBlockedByTakeoverPause("ui_click", VirtualDisplaySessionManager.SessionState.PAUSED_FOR_TAKEOVER),
            "ui_click blocked while paused for takeover"
        );
        check(
            HeirUiControlExecutor.isBlockedByTakeoverPause("app_function_execute", VirtualDisplaySessionManager.SessionState.PAUSED_FOR_TAKEOVER),
            "app_function_execute blocked while paused for takeover"
        );
        check(
            !HeirUiControlExecutor.isBlockedByTakeoverPause("ui_read_tree", VirtualDisplaySessionManager.SessionState.PAUSED_FOR_TAKEOVER),
            "ui_read_tree remains allowed while paused for takeover"
        );
        check(
            !HeirUiControlExecutor.isBlockedByTakeoverPause("virtual_display_release", VirtualDisplaySessionManager.SessionState.PAUSED_FOR_TAKEOVER),
            "virtual_display_release remains allowed while paused for takeover"
        );

        HeirUiControlExecutor executor = new HeirUiControlExecutor(null, null);
        HeirUiControlExecutor.StepOutcome unownedDisplayLaunch = executor.executeOperation(
            new JSONObject().put("type", "virtual_display_launch").put("packageName", "org.mozilla.firefox").put("displayId", 99),
            0,
            "org.mozilla.firefox"
        );
        check(
            "refused".equals(unownedDisplayLaunch.outcome) && "INVALID_DISPLAY_ID".equals(unownedDisplayLaunch.refusalCode),
            "launching onto unowned virtual display refused"
        );

        HeirUiControlExecutor.StepOutcome vdPkgMismatch = executor.executeOperation(
            new JSONObject().put("type", "virtual_display_create").put("packageName", "com.android.chrome"),
            0,
            "org.mozilla.firefox"
        );
        check(
            "refused".equals(vdPkgMismatch.outcome) && "PACKAGE_MISMATCH".equals(vdPkgMismatch.refusalCode),
            "virtual_display_create mismatched package refused"
        );

        HeirUiControlExecutor.StepOutcome discoverMismatch = executor.executeOperation(
            new JSONObject().put("type", "app_functions_discover").put("packageName", "com.android.chrome"),
            0,
            "org.mozilla.firefox"
        );
        check(
            "refused".equals(discoverMismatch.outcome) && "PACKAGE_MISMATCH".equals(discoverMismatch.refusalCode),
            "app_functions_discover mismatched package refused"
        );

        HeirUiControlExecutor.StepOutcome unownedRelease = executor.executeOperation(
            new JSONObject().put("type", "virtual_display_release").put("displayId", 99),
            0,
            "org.mozilla.firefox"
        );
        check(
            "refused".equals(unownedRelease.outcome) && "INVALID_DISPLAY_ID".equals(unownedRelease.refusalCode),
            "releasing unowned virtual display refused"
        );

        check(
            "org.mozilla.firefox".equals(HeirUiControlExecutor.resolveLeasedPackage("", "org.mozilla.firefox")),
            "empty explicit package falls back to leased package"
        );
        check(
            "org.mozilla.firefox".equals(HeirUiControlExecutor.resolveLeasedPackage("org.mozilla.firefox", "org.mozilla.firefox")),
            "matching explicit and leased packages resolve cleanly"
        );
        check(
            HeirUiControlExecutor.resolveLeasedPackage("com.android.chrome", "org.mozilla.firefox") == null,
            "mismatched explicit package returns null"
        );
    }

    /** Standalone JVM entry point for fast verification without Gradle overhead. */
    public static void main(String[] args) throws Exception {
        HeirControlPolicyTest suite = new HeirControlPolicyTest();
        suite.testPolicyRules();
        suite.testSensitiveFieldRedactionPrivateBrowsersAndActivityRetention();
        suite.testExecutorRefusals();
        suite.testExecutorHardeningGuards();
        suite.testExecutorExceptionReceiptDeduplicationAndLifecycle();
        suite.testStartupPushPostActuationSnapshotAndDedicatedInterruptWorker();
        suite.testIdleTierNoneSkipsPollingUntilConnected();
    }
}
