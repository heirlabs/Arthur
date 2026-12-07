// SPDX-License-Identifier: Apache-2.0
package com.android.server.pm.permission;

/** Factory default for Heir's shared Files view; an owner's existing allow/deny is retained. */
final class HeirSharedStoragePolicy {
    static final String PACKAGE = "es.heir.phone";
    static final String GRANTED_SETTING = "heir_shared_storage_default_granted";
    private HeirSharedStoragePolicy() {}
    static boolean shouldGrant(int userId, String name, boolean enabledAndInstalled,
            boolean preinstalled, boolean requested, boolean unconfigured) {
        return userId == 0 && PACKAGE.equals(name) && enabledAndInstalled && preinstalled
                && requested && unconfigured;
    }
    static boolean shouldGrant(int userId, String name, boolean enabledAndInstalled,
            boolean preinstalled, boolean requested, boolean unconfigured, boolean alreadyApplied) {
        return !alreadyApplied
                && shouldGrant(userId, name, enabledAndInstalled, preinstalled, requested, unconfigured);
    }
}
