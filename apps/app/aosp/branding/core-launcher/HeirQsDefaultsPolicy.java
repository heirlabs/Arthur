// SPDX-License-Identifier: Apache-2.0
package com.android.systemui.qs.pipeline.data.repository;

import com.android.systemui.qs.HeirCoreLauncherPolicy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Update known stock layouts once; owner layouts are kept. */
public final class HeirQsDefaultsPolicy {
    public static final String HEIR = tile(HeirCoreLauncherPolicy.PACKAGE);
    /**
     * Recorded once the owner's QS layout has been reviewed (either migrated from stock or kept
     * as a custom layout). Version 2 migrated known stock layouts once; version 3 records the
     * settled state so later owner edits that happen to match stock order are never overwritten.
     */
    public static final int VERSION = 3;
    public static final String VERSION_SETTING = "heir_qs_layout_migration_version";
    private static final int STOCK_LAYOUT_VERSION = 2;
    private HeirQsDefaultsPolicy() {}

    private static String tile(String packageName) {
        return "custom(" + packageName + "/.HeirQuickSettingsTile)";
    }
    public static List<String> migrate(List<String> saved, List<String> defaults, int reviewedVersion) {
        return shouldMigrate(saved, defaults, reviewedVersion) ? defaults : saved;
    }

    public static boolean shouldMigrate(List<String> saved, List<String> defaults, int reviewedVersion) {
        if (reviewedVersion >= STOCK_LAYOUT_VERSION || !defaults.contains(HEIR)) return false;
        for (String stock : Arrays.asList(
                "internet,bt,dnd,cast,flashlight,airplane,rotation,wallet,alarm,controls,screenrecord,battery",
                "wifi,bt,dnd,cast,flashlight,airplane,rotation,wallet,alarm,controls,screenrecord,battery",
                "wifi,bt,cell,cast,dnd,wallet,airplane,rotation,flashlight,battery,alarm,controls,screenrecord")) {
            List<String> old = Arrays.asList(stock.split(","));
            if (saved.equals(old)) return true;
            List<String> branded = new ArrayList<>();
            branded.add(HEIR);
            branded.addAll(old);
            if (saved.equals(branded)) return true;
        }
        return false;
    }
}
