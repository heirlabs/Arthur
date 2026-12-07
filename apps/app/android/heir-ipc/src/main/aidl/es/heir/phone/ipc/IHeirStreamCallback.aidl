package es.heir.phone.ipc;

oneway interface IHeirStreamCallback {
    void onHead(String callId, long index, int status, String headersJson);
    void onChunk(String callId, long index, in byte[] chunk);
    void onEnd(String callId, String kind, String failCode);
}
