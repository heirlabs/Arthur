package es.heir.phone;

import ai.eliza.plugins.media.OwnedMediaConfig;

/**
 * Heir's installed media identities for the shared native media module. These names stay fixed
 * so installed receipts, journals, pending video snapshots and
 * published copies keep resolving: preferences {@code heir-photo-edit-results},
 * {@code heir-kept-captures} and {@code heir-video-copy-results-v1}, the cache directory
 * {@code heir-video-edits}, and the MediaStore folders and display-name prefixes below.
 */
final class HeirMediaConfig {
 static final OwnedMediaConfig MEDIA=OwnedMediaConfig.builder("heir")
   .edits("Pictures/HEIR/Edits/","Heir-edit-").captures("DCIM/Camera/","SCAN_")
   .videoEdits("Movies/HEIR/Edits/","Heir-video-edit-").build();
 /** Same-origin path of video playback capabilities served to the renderer. */
 static final String PLAYBACK_PATH="/_heir_owned_video/";
 private HeirMediaConfig(){}
}
