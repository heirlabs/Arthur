package es.heir.phone.ipc;

import android.os.ParcelFileDescriptor;

oneway interface IHeirRequestCallback {
    void onResponse(String callId, int status, in byte[] inlineBody, in ParcelFileDescriptor bodyFd);
    void onError(String callId, String failCode, String message);
}
