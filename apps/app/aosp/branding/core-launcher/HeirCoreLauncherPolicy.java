// SPDX-License-Identifier: Apache-2.0
package com.android.systemui.qs;

/** Only the enabled, preinstalled Heir currently holding Home is a core launcher. */
public final class HeirCoreLauncherPolicy {
    public static final String PACKAGE = "es.heir.phone";
    private HeirCoreLauncherPolicy() {}
    public static boolean protects(String name, boolean enabled, boolean preinstalled,
            boolean currentHome) {
        return PACKAGE.equals(name) && enabled && preinstalled && currentHome;
    }
}
