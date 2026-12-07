package es.heir.phone.ipc;

import android.os.ParcelFileDescriptor;
import es.heir.phone.ipc.IHeirRequestCallback;
import es.heir.phone.ipc.IHeirStreamCallback;
import es.heir.phone.ipc.IHeirEventCallback;

interface IHeirAgentBroker {
    String getStatusJson();
    String lifecycleCommand(String command);
    void request(
        String callId,
        String method,
        String path,
        in byte[] inlineBody,
        in ParcelFileDescriptor bodyFd,
        String headersJson,
        IHeirRequestCallback cb
    );
    void requestStream(
        String callId,
        String method,
        String path,
        in byte[] inlineBody,
        in ParcelFileDescriptor bodyFd,
        String headersJson,
        IHeirStreamCallback cb
    );
    boolean abort(String callId);
    void subscribeEvents(String subId, String topic, String clientId, IHeirEventCallback cb);
    void unsubscribeEvents(String subId);
}
