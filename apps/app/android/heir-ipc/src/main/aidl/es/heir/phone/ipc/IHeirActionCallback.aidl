package es.heir.phone.ipc;

oneway interface IHeirActionCallback {
    void onResult(String claimId, boolean switched, String resultJson, String errorCode);
}
