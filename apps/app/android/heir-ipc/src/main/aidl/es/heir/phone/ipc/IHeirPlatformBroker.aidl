package es.heir.phone.ipc;

import android.os.ParcelFileDescriptor;
import es.heir.phone.ipc.IHeirCloudCallback;
import es.heir.phone.ipc.IHeirEventCallback;
import es.heir.phone.ipc.IHeirSavedNoteVisit;

interface IHeirPlatformBroker {
    void cloudRequest(
        String callId,
        String method,
        String path,
        String queryJson,
        String headersJson,
        in byte[] inlineBody,
        in ParcelFileDescriptor bodyFd,
        String expectedCredentialId,
        String expectedSessionCredentialId,
        IHeirCloudCallback cb
    );
    String signInCall(String method, String argsJson);
    String secureStoreCall(String op, String key, String expected, String value);
    boolean setAgentGoogleConsent(boolean gmailChanges, boolean calendarEdits);
    String diagnosticsFactsJson();
    String corePluginCall(String pluginName, String method, String argsJson);
    void registerSignInObserver(IHeirEventCallback cb);
    void unregisterSignInObserver(IHeirEventCallback cb);
    boolean launchSiblingApp(String targetPackage, String uri, String extrasJson);
    boolean openHeirOverlay(String entrySource, String initialQuery, boolean startVoice);
    String transcribeSavedNoteWindow(String requestId, in ParcelFileDescriptor audio, int byteCount, IHeirSavedNoteVisit visit);
}
