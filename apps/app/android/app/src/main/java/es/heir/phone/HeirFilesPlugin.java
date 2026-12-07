package es.heir.phone;

import ai.eliza.plugins.filesystem.FilesPlugin;
import android.Manifest;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;

/** Shared storage with Heir’s existing Trash and selected-document registry. */
@CapacitorPlugin(name="ElizaFiles", permissions={
 @Permission(alias="legacyStorage", strings={Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE})
})
public final class HeirFilesPlugin extends FilesPlugin {
 static final String TRASH_FOLDER = ".Trash-heir";
 @Override protected String trashFolder() { return TRASH_FOLDER; }
 @Override protected SelectionRegistry selections() {
  return HeirSelectedDocumentsPlugin.documents(getContext())::authorize;
 }
}
