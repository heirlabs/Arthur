package es.heir.phone;

final class HostedStorageFault extends Exception {
 HostedStorageFault(Throwable cause) { super("Encrypted result storage unavailable", cause); }
}
