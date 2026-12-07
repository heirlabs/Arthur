# Heir OS screenshot-to-chat action and overlay exclusion

This is an additive source packet for `platform/frameworks/base` revision
`94b4c163b7dfe5ce3607f7bb8456f9573f7de57d` (Android 17). Its reviewed patch hash is
recorded in `manifest.json`. This package does not claim a completed SystemUI/services
build, image boot, or physical acceptance; those belong to separate build and device
receipts.

## Behavior

1. **Never screenshot chat itself; capture the app underneath:**
   - `WindowManagerService.captureDisplay` / `getCaptureArgs` uses
     `HeirScreenshotExclusionPolicy` to exclude visible SurfaceFlinger layers owned by
     `es.heir.phone.os.overlay` (translucent Ask Arthur sheet and HUD) and overlay /
     voice-interaction windows owned by `es.heir.phone` whenever an
     underlying visible app or wallpaper window exists.
   - Surface exclusion appends safe `SurfaceControl` copies via
     `ScreenCaptureInternal.CaptureArgs.Builder.addExcludeLayers` (preserving any
     caller-supplied `mExcludeLayers`), runs inside `try`/`finally` for both
     non-`SYSTEM_UID` and `SYSTEM_UID` callers, and releases only newly allocated
     copies on `SYSTEM_UID` or error paths, leaving live window surfaces and caller
     handles intact.
   - `ScreenshotPolicy` skips `es.heir.phone.os.overlay` translucent tasks when
     selecting `topRootTask` and `contentTask`, attributing the screenshot and
     `AssistContent` to the underlying app.
2. **Save normally and show `[ Share ]` + `[ Add to chat ]`:**
   - Upstream `ScreenshotController` MediaStore saving, thumbnail preview Edit action,
     `[ Share ]` action, and long-screenshot scroll capture stay completely untouched.
   - When `R.bool.config_heir_screenshot_action_enabled` is true (default false in
     upstream source, enabled via `HeirSystemUIOverlay`), `DefaultScreenshotActionsProvider`
     resolves an admitted preinstalled system Heir chat target for the screenshot's user
     in priority order `es.heir.phone.os.overlay` -> `es.heir.phone.native.assistant`
     -> `es.heir.phone` for `es.heir.phone.action.ADD_SCREENSHOT_TO_CHAT`
     (`image/png`).
   - On phones, `[ Add to chat ]` pairs with `[ Share ]` while tapping the screenshot
     thumbnail preview continues to open Edit. When the flag is off, no admitted target
     is installed/enabled/unsuspended, or the screenshot is a standalone chat screen,
     SystemUI falls back to stock `[ Share ]` + `[ Edit ]`.
   - Tapping `[ Add to chat ]` launches an explicit verified component Intent carrying
     `Intent.EXTRA_STREAM`, matching `ClipData`, `Intent.EXTRA_SUBJECT`,
     `es.heir.phone.extra.SCREENSHOT_SOURCE_PACKAGE`, and read-only URI permission
     (`FLAG_GRANT_READ_URI_PERMISSION | FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_SINGLE_TOP`).

## Reproduce and verify

Run from this directory with Python 3, Git, JDK 17+, and Android API 36 SDK:

```sh
python3 fetch.py
python3 prepare.py
python3 test_screenshot_action.py
```

For read-only source admission on a reviewed `frameworks/base` checkout:

```sh
python3 ../system-entry/apply.py /path/to/frameworks/base --manifest manifest.json
```

Pass `--apply` only on the prepared component build checkout.
