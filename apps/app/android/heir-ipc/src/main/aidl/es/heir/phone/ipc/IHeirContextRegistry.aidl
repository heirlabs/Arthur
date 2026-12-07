package es.heir.phone.ipc;

import es.heir.phone.ipc.IHeirContextObserver;

interface IHeirContextRegistry {
    void registerClient(IBinder clientToken);
    void publishContext(String view, String route, String snapshotJson, boolean sensitive, long leaseMs);
    void clearContext(String view);
    String getActiveContextJson();
    void registerContextObserver(IHeirContextObserver observer);
    void unregisterContextObserver(IHeirContextObserver observer);
}
