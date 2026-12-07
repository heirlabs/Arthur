// spec/app/platform/index.md, "Story: Reach the phone's native capabilities"; spec/app/platform/adoption.md, "A journal of the phone that keeps its earlier slot's name is moved into this Heir's store the first time it is read, and one held only in the earlier store that cannot be moved is never read as empty"; spec/app/messages/sending.md, "The phone's journal begins from the earlier Heir's, so a send that Heir journaled is read back and never sent again"
package es.heir.phone;

import ai.eliza.plugins.securestore.nativeonly.NativeSecureStore;
import ai.eliza.plugins.securestore.nativeonly.SecureSlotPolicy;
import android.content.Context;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class HeirSecureSlots {
 private static final SecureSlotPolicy POLICY = SecureSlotPolicy.parse(Map.of(
  "nativeOnly", List.of("action-journal", "device-execution", InboxNoticeDelivery.SLOT, HeirLegacySms.LEDGER),
  "slots", List.of(Map.of(
   "pattern", Pattern.quote(DeviceExecutionJournal.SLOT),
   "access", "nativeOnly",
   "limit", DeviceExecutionJournal.SLOT_BYTES
  ), Map.of("pattern", Pattern.quote(InboxNoticeDelivery.SLOT), "access", "nativeOnly", "limit", 1_048_576),
   Map.of("pattern", Pattern.quote(HeirLegacySms.LEDGER), "access", "nativeOnly", "limit", HeirLegacySms.LEDGER_BYTES))
 ));
 private static HeirSecureSlots shared;
 private final Context context;
 private final NativeSecureStore store;
 private final Set<String> settled = new HashSet<>();

 private HeirSecureSlots(Context context) {
  this.context = context.getApplicationContext();
  store = new NativeSecureStore(this.context, POLICY);
 }

 static synchronized HeirSecureSlots of(Context context) {
  if (shared == null) shared = new HeirSecureSlots(context);
  return shared;
 }

 synchronized String read(String slot) throws Exception {
  String current = store.get(slot);
  if (settled.contains(slot) || !HeirEarlier.JOURNALS.matcher(slot).matches()) return current;
  String earlier;
  try {
   earlier = HeirEarlier.read(context, slot);
  } catch (Exception unreadable) {
   if (current == null && slot.equals(HeirTelephony.JOURNAL_SLOT)) throw unreadable;
   earlier = null;
  }
  if (earlier != null && current == null && !copied(slot, earlier)) return earlier;
  settled.add(slot);
  if (earlier == null) return current;
  try { HeirEarlier.clear(context, slot, earlier); } catch (Exception clearedOnTheNextRun) { }
  return current == null ? earlier : current;
 }

 private boolean copied(String slot, String value) {
  try {
   store.set(slot, value);
   return value.equals(store.get(slot));
  } catch (Exception refused) {
   return false;
  }
 }

 synchronized void write(String slot, String value) throws Exception {
  if (value != null) {
   store.set(slot, value);
   return;
  }
  store.remove(slot);
  if (HeirEarlier.JOURNALS.matcher(slot).matches()) HeirEarlier.remove(context, slot);
 }
}
