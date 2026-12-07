// spec/app/shell/index.md, "Phone and Messages exist only on a Heir image, and Contacts only where that image admits it"; spec/app/contacts/index.md, "Confirming deletes the contact that was shown"
package es.heir.phone;

import ai.eliza.plugins.contacts.AddressBookPlugin;
import android.Manifest;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;

@CapacitorPlugin(name = "ElizaContacts", permissions = {
 @Permission(alias = "contacts", strings = { Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS })
})
public final class HeirContactsPlugin extends AddressBookPlugin {
 @Override protected boolean admitted() { return HeirImageCapability.verified(getContext()); }

 @Override protected DeletionWindow deletionWindow() {
  return (kind, target) -> HeirTelephonyDeletions.stage(getContext(), kind, target);
 }
}
