package es.heir.phone.ipc;

oneway interface IHeirContextObserver {
    void onContextChanged(String activeContextJson);
}
