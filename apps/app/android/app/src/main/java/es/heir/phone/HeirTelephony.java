// spec/app/telephony/messages.md; spec/app/messages/sending.md, "The phone's journal begins from the earlier Heir's, so a send that Heir journaled is read back and never sent again"
package es.heir.phone;

import ai.eliza.plugins.messages.SmsTelephonyConfiguration;

final class HeirTelephony {
 private HeirTelephony() {}
 static final String JOURNAL_SLOT = "sms-send-ledger:v1:device";
 static final int JOURNAL_BYTES = 1024 * 1024;
 static final SmsTelephonyConfiguration CONFIGURATION = new SmsTelephonyConfiguration(
  HeirLegacySms.LEDGER, "heir-sms-sends.journal", "heir-sms-operation:v1:",
  "es.heir.phone.SMS_SENT", "es.heir.phone.SMS_DELIVERED",
  "heiros-sms", "operationId", "partIndex", HeirImageCapability.featureName(BuildConfig.APPLICATION_ID),
  HeirSmsSendReceiver.class, HeirImageCapability::verified,
  context -> {
   HeirSecureSlots slots = HeirSecureSlots.of(context);
   // The SDK opens this store under its journal lock, before any receipt or dispatch uses it.
   HeirLegacySms.adoptLedger(context, slots);
   return new SmsTelephonyConfiguration.JournalStore() {
    @Override public String read(String slot) throws Exception { return slots.read(slot); }
    @Override public void write(String slot, String value) throws Exception {
     slots.write(slot, value);
     if (!value.equals(slots.read(slot))) throw new IllegalStateException("SMS journal write is unconfirmed");
    }
   };
  }).withMmsFiles(BuildConfig.APPLICATION_ID + ".mms");
}
