# Heir OS Native Android Suite (Pure Kotlin + Jetpack Compose Material 3)

AOSP product and `system_ext` prebuilt packaging for the 6 pure native Kotlin + Jetpack Compose
Material 3 APKs in `apps/app/android/heir-native/`. Zero WebViews and zero Capacitor runtime
dependencies are used in the native UI layer.

## Native package definitions

| Soong Module | Application ID | Partition | Overrides | Role |
| --- | --- | --- | --- | --- |
| `HeirOsSettings` | `es.heir.phone.os.settings` | `system_ext/priv-app` | none | Seeker/GrapheneOS-style `IA_SETTINGS` homepage entry ("Heir OS") for Agent, Phone Use, Notification Summaries, Sandboxed Play, and Themes & Navigation |
| `HeirOverlay` | `es.heir.phone.os.overlay` | `system_ext/priv-app` | none | Translucent edge-to-edge Ask Arthur system bottom sheet (`ACTION_ASSIST`) and Phone Use live HUD / mandatory human-takeover overlay |
| `HeirAssistant` | `es.heir.phone.native.assistant` | `product/app` | `QuickSearchBox` | Native Material 3 Heir Assistant & Voice app |
| `HeirNativePhone` | `es.heir.phone.native.phone` | `product/app` | `Dialer`, `Contacts` | Consolidated native Material 3 Phone & Contacts app |
| `HeirMessages` | `es.heir.phone.native.messages` | `product/app` | `messaging` | Native Material 3 SMS/RCS Messages app |
| `HeirNotes` | `es.heir.phone.native.notes` | `product/app` | none | Native Material 3 Notes & checklists app |

## Why `system_ext/priv-app` for `HeirOsSettings` and `HeirOverlay`

- Stock AOSP Settings (`com.android.settings`) discovers third-party homepage tiles via
  `com.android.settings.action.IA_SETTINGS` (`com.android.settings.category.ia.homepage`) only for
  apps installed on system partitions (`system_ext` / `product` / `system`). Placing
  `HeirOsSettings` in `system_ext/priv-app` ensures **"Heir OS"** appears natively inside
  Android System Settings without patching Settings Java UI code.
- `privapp-permissions-heir-native-suite.xml` grants strictly least-privilege permissions:
  - `es.heir.phone.os.settings`: `android.permission.CHANGE_OVERLAY_PACKAGES` (to toggle curated
    OKLCH RRO theme packs and navigation-mode overlays live).
  - `es.heir.phone.os.overlay`: `android.permission.START_ACTIVITIES_FROM_BACKGROUND` (to launch
    target activities cleanly from the system assist overlay).
  - The allowlist is scoped to the Settings and Overlay packages above.

## Image staging

The entries in `Android.bp` describe six prebuilt APKs under `apks/`. Enable
pure-native staging with `--with-native-ui` on `pnpm aosp suite validate` and
`pnpm aosp suite stage` (optionally passing `--native-apks-dir DIR` when the
six native APKs live in a separate directory from the thin suite APKs). When
`--with-native-ui` is enabled, `pnpm aosp suite stage` verifies that every
native APK matches Heir Core's APK signing certificate for `AGENT_IPC` parity,
skips the four overlapping legacy thin apps (`phone`, `messages`, `notes`,
`settings`), removes conflicting stock `overrides` on remaining thin apps,
updates `config_defaultNotes` to `es.heir.phone.native.notes`, and rewrites
Launcher3's `partner_default_layout.xml` to pin the native flagship activities.
Without `--with-native-ui`, `pnpm aosp suite stage` continues to package all
apps listed in [`android/suite/apps.json`](../../android/suite/apps.json).

## Verification

```bash
python3 apps/app/aosp/native-suite/test_native_suite_plan.py
```
