package es.heir.phone.runtime;

import es.heir.phone.ipc.IHeirEventCallback;
import es.heir.phone.ipc.IHeirPlatformBroker;
import android.os.DeadObjectException;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import com.getcapacitor.JSObject;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONException;

/** Core-proxied {@code HeirLocalLlm} plugin delegating on-device Gemma catalog, downloads, lifecycle, inference, and progress events to HeirCore. */
@CapacitorPlugin(name = "HeirLocalLlm")
public final class RemoteLocalLlmPlugin extends CorePluginProxy {
    private static final String EVENT_DOWNLOAD_PROGRESS = "downloadProgress";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicReference<IBinder> registeredBrokerBinder = new AtomicReference<>();
    private volatile boolean destroyed;

    private final IHeirEventCallback.Stub progressObserver = new IHeirEventCallback.Stub() {
        @Override public void onEvent(String subId, long index, String eventJson) {
            if (destroyed || !EVENT_DOWNLOAD_PROGRESS.equals(subId)) return;
            JSObject payload;
            try {
                payload = eventJson == null || eventJson.isBlank() ? new JSObject() : new JSObject(eventJson);
            } catch (JSONException malformed) {
                payload = new JSObject();
            }
            JSObject finalPayload = payload;
            mainHandler.post(() -> {
                if (!destroyed) {
                    notifyListeners(EVENT_DOWNLOAD_PROGRESS, finalPayload);
                }
            });
        }

        @Override public void onEnd(String subId, String kind, String failCode) {
            registeredBrokerBinder.set(null);
        }
    };

    @Override protected String corePluginName() { return "HeirLocalLlm"; }

    @Override public void load() {
        destroyed = false;
        super.load();
        registerObserverAsync();
    }

    @Override protected void handleOnDestroy() {
        destroyed = true;
        mainHandler.removeCallbacksAndMessages(null);
        if (registeredBrokerBinder.getAndSet(null) != null) {
            IHeirPlatformBroker broker = peekBroker();
            if (broker != null) {
                try {
                    broker.unregisterSignInObserver(progressObserver);
                } catch (RemoteException | SecurityException ignored) {
                }
            }
        }
        super.handleOnDestroy();
    }

    @PluginMethod public void catalog(PluginCall call) { forwardLocalLlm(call, "catalog"); }
    @PluginMethod public void status(PluginCall call) { forwardLocalLlm(call, "status"); }
    @PluginMethod public void download(PluginCall call) { forwardLocalLlm(call, "download"); }
    @PluginMethod public void cancelDownload(PluginCall call) { forwardLocalLlm(call, "cancelDownload"); }
    @PluginMethod public void activate(PluginCall call) { forwardLocalLlm(call, "activate"); }
    @PluginMethod public void unload(PluginCall call) { forwardLocalLlm(call, "unload"); }
    @PluginMethod public void delete(PluginCall call) { forwardLocalLlm(call, "delete"); }
    @PluginMethod public void generate(PluginCall call) { forwardLocalLlm(call, "generate"); }
    @PluginMethod public void setMode(PluginCall call) { forwardLocalLlm(call, "setMode"); }

    private void registerObserverAsync() {
        if (destroyed) return;
        runBackground(() -> {
            if (destroyed) return;
            IHeirPlatformBroker broker = connectBroker();
            if (broker != null) ensureObserverRegistered(broker);
        });
    }

    private void ensureObserverRegistered(IHeirPlatformBroker broker) {
        if (destroyed || broker == null) return;
        IBinder remote = broker.asBinder();
        if (remote == null) return;
        IBinder previous = registeredBrokerBinder.get();
        if (previous == remote) return;
        if (!registeredBrokerBinder.compareAndSet(previous, remote)) return;
        try {
            broker.registerSignInObserver(progressObserver);
            if (destroyed) {
                registeredBrokerBinder.compareAndSet(remote, null);
                try {
                    broker.unregisterSignInObserver(progressObserver);
                } catch (RemoteException | SecurityException ignored) {
                }
            }
        } catch (RemoteException | SecurityException failed) {
            registeredBrokerBinder.compareAndSet(remote, null);
            if (failed instanceof DeadObjectException) invalidateBroker(broker);
        }
    }

    private void forwardLocalLlm(PluginCall call, String method) {
        String argsJson = call.getData() == null ? "{}" : call.getData().toString();
        runOnWorker(call, () -> {
            IHeirPlatformBroker broker = connectBroker();
            if (broker == null) {
                call.reject("HeirCoreUnavailable", "HeirCoreUnavailable");
                return;
            }
            ensureObserverRegistered(broker);
            try {
                String raw = broker.corePluginCall(corePluginName(), method, argsJson);
                resolveCoreReply(call, raw);
            } catch (RemoteException | SecurityException refused) {
                if (refused instanceof DeadObjectException) {
                    registeredBrokerBinder.set(null);
                    invalidateBroker(broker);
                }
                String code = refused instanceof SecurityException ? "Rejected" : "HeirCoreUnavailable";
                call.reject(code, code);
            }
        });
    }
}
