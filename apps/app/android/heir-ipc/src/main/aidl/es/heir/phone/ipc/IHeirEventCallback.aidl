package es.heir.phone.ipc;

oneway interface IHeirEventCallback {
    void onEvent(String subId, long index, String eventJson);
    void onEnd(String subId, String kind, String failCode);
}
