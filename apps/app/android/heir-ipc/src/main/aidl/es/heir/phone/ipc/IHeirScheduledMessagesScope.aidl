package es.heir.phone.ipc;

interface IHeirScheduledMessagesScope {
    boolean current();
    oneway void answered(String result);
}
