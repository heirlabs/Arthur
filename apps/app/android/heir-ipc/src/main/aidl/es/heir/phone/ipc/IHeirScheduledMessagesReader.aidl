package es.heir.phone.ipc;

import es.heir.phone.ipc.IHeirScheduledMessagesScope;

interface IHeirScheduledMessagesReader {
    oneway void read(long startAt, long endAt, long deadline, IHeirScheduledMessagesScope scope);
    oneway void cancel(IHeirScheduledMessagesScope scope);
}
