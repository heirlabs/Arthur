from pathlib import Path
import json
import os
import re
import subprocess
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
BRANDING_SYSTEM_ENTRY = ROOT.parent / 'branding' / 'system-entry'
sys.path.insert(0, str(BRANDING_SYSTEM_ENTRY))

from portable_tools import android_api_jar, find_repo_root, java_binary

REPO = find_repo_root(ROOT)
API = android_api_jar(36)
ANDROID_NS = '{http://schemas.android.com/apk/res/android}'
RELEASE_SIGNER = ROOT.parent / 'signing' / 'release-signer.json'


def find_aidl_binary():
    explicit = os.environ.get('HEIR_AIDL_BIN')
    if explicit:
        return Path(explicit).expanduser().resolve()
    sdk_root = API.parent.parent.parent
    build_tools = sdk_root / 'build-tools'
    if build_tools.is_dir():
        candidates = sorted(build_tools.iterdir(), reverse=True)
        for directory in candidates:
            candidate = directory / 'aidl'
            if candidate.is_file():
                return candidate
    raise RuntimeError(f'aidl binary not found under {build_tools}')


HIDDEN_API_STUBS = {
    'android/os/InputEventInjectionSync.java': (
        'package android.os;'
        'public interface InputEventInjectionSync {'
        '    int NONE = 0;'
        '    int WAIT_FOR_RESULT = 1;'
        '    int WAIT_FOR_FINISHED = 2;'
        '}'
    ),
    'android/hardware/input/InputManagerGlobal.java': (
        'package android.hardware.input;'
        'import android.view.InputEvent;'
        'public final class InputManagerGlobal {'
        '    public static InputManagerGlobal getInstance() { return null; }'
        '    public boolean injectInputEvent(InputEvent event, int mode) { return false; }'
        '}'
    ),
    'android/window/ScreenCapture.java': (
        'package android.window;'
        'public final class ScreenCapture {'
        '    public static final class ScreenCaptureParams {'
        '        public static final int SECURE_CONTENT_POLICY_REDACT = 0;'
        '        public static final int SECURE_CONTENT_POLICY_CAPTURE = 1;'
        '        public static final int SECURE_CONTENT_POLICY_THROW_EXCEPTION = 2;'
        '        public static final int PROTECTED_CONTENT_POLICY_REDACT = 0;'
        '    }'
        '}'
    ),
    'android/window/ScreenCaptureInternal.java': (
        'package android.window;'
        'import android.graphics.Bitmap;'
        'import android.graphics.ColorSpace;'
        'import android.hardware.HardwareBuffer;'
        'public final class ScreenCaptureInternal {'
        '    public static class CaptureArgs {'
        '        public static class Builder<T extends Builder<T>> {'
        '            @SuppressWarnings("unchecked")'
        '            protected T getThis() { return (T) this; }'
        '            public T setSecureContentPolicy(int policy) { return getThis(); }'
        '            public T setProtectedContentPolicy(int policy) { return getThis(); }'
        '            public CaptureArgs build() { return new CaptureArgs(); }'
        '        }'
        '    }'
        '    public static class ScreenCaptureListener {}'
        '    public static abstract class SynchronousScreenCaptureListener extends ScreenCaptureListener {'
        '        public abstract ScreenshotHardwareBuffer getBuffer();'
        '    }'
        '    public static class ScreenshotHardwareBuffer {'
        '        public HardwareBuffer getHardwareBuffer() { return null; }'
        '        public ColorSpace getColorSpace() { return null; }'
        '        public boolean containsSecureLayers() { return false; }'
        '        public Bitmap asBitmap() { return null; }'
        '    }'
        '    public static SynchronousScreenCaptureListener createSyncCaptureListener() { return null; }'
        '}'
    ),
    'android/view/IWindowManager.java': (
        'package android.view;'
        'import android.os.RemoteException;'
        'import android.window.ScreenCaptureInternal;'
        'public interface IWindowManager {'
        '    void captureDisplay(int displayId, ScreenCaptureInternal.CaptureArgs captureArgs,'
        '            ScreenCaptureInternal.ScreenCaptureListener listener) throws RemoteException;'
        '}'
    ),
    'android/view/WindowManagerGlobal.java': (
        'package android.view;'
        'public final class WindowManagerGlobal {'
        '    public static IWindowManager getWindowManagerService() { return null; }'
        '}'
    ),
}


class ControlBridgePlanTest(unittest.TestCase):
    def test_aosp_build_manifest_permissions_and_sepolicy_invariants(self):
        bp = (ROOT / 'Android.bp').read_text()
        self.assertIn('name: "HeirControlBridge"', bp)
        self.assertIn('privileged: true', bp)
        self.assertIn('system_ext_specific: true', bp)
        self.assertNotIn('product_specific: true', bp)
        self.assertIn('certificate: "platform"', bp)
        self.assertIn('platform_apis: true', bp)
        self.assertIn('name: "HeirControlBridgePrivappPermissions"', bp)
        self.assertEqual(bp.count('system_ext_specific: true'), 2)

        mk = (ROOT / 'control-bridge.mk').read_text()
        self.assertIn('HeirControlBridge', mk)
        self.assertIn('HeirControlBridgePrivappPermissions', mk)
        self.assertIn('SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS += $(heir_control_bridge_dir)/sepolicy', mk)

        manifest = ET.fromstring((ROOT / 'AndroidManifest.xml').read_text())
        self.assertEqual(manifest.attrib['package'], 'es.heir.phone.controlbridge')
        perms = {node.attrib[ANDROID_NS + 'name'] for node in manifest.findall('uses-permission')}
        self.assertEqual(perms, {
            'android.permission.INJECT_EVENTS',
            'android.permission.READ_FRAME_BUFFER',
            'android.permission.ACCESS_SURFACE_FLINGER',
            'android.permission.WRITE_SECURE_SETTINGS',
            'android.permission.ADD_TRUSTED_DISPLAY',
            'android.permission.CAPTURE_VIDEO_OUTPUT',
            'android.permission.START_ACTIVITIES_FROM_BACKGROUND',
        })
        self.assertNotIn('android.permission.INTERNET', perms)
        queries = manifest.find('queries')
        self.assertIsNotNone(queries)
        queried_packages = {node.attrib[ANDROID_NS + 'name'] for node in queries.findall('package')}
        self.assertIn('es.heir.phone', queried_packages)
        self.assertIn('es.heir.phone.os.settings', queried_packages)

        privapp = ET.fromstring((ROOT / 'privapp-permissions-heir-control.xml').read_text())
        blocks = privapp.findall('privapp-permissions')
        self.assertEqual(len(blocks), 1)
        self.assertEqual(blocks[0].attrib['package'], 'es.heir.phone.controlbridge')
        granted = {p.attrib['name'] for p in blocks[0].findall('permission')}
        self.assertEqual(granted, {
            'android.permission.READ_FRAME_BUFFER',
            'android.permission.WRITE_SECURE_SETTINGS',
            'android.permission.ADD_TRUSTED_DISPLAY',
            'android.permission.CAPTURE_VIDEO_OUTPUT',
            'android.permission.START_ACTIVITIES_FROM_BACKGROUND',
        })

        te = (ROOT / 'sepolicy' / 'heir_control_bridge.te').read_text()
        self.assertIn('type heir_control_bridge, domain, coredomain;', te)
        self.assertIn('app_domain(heir_control_bridge)', te)
        self.assertNotIn('net_domain(', te)
        self.assertIn('neverallow heir_control_bridge self:{ tcp_socket udp_socket rawip_socket icmp_socket packet_socket }', te)
        for svc in [
            'window_service',
            'input_service',
            'surfaceflinger_service',
            'accessibility_service',
            'settings_service',
            'display_service',
            'activity_task_service',
        ]:
            self.assertIn(svc, te)

        seapp = (ROOT / 'sepolicy' / 'seapp_contexts').read_text().strip()
        self.assertIn('seinfo=platform', seapp)
        self.assertIn('name=es.heir.phone.controlbridge', seapp)
        self.assertIn('isPrivApp=true', seapp)
        self.assertIn('domain=heir_control_bridge', seapp)

        aosp_aidl = (ROOT / 'aidl/es/heir/phone/control/IHeirControlBridge.aidl').read_text()
        android_aidl = (
            ROOT.parent.parent
            / 'android/heir-control/src/main/aidl/es/heir/phone/control/IHeirControlBridge.aidl'
        ).read_text()
        self.assertEqual(aosp_aidl, android_aidl, 'AOSP and heir-control AIDL files must match')
        for symbol in [
            'createVirtualDisplay',
            'releaseVirtualDisplay',
            'launchPackageOnDisplay',
            'listVirtualDisplays',
            'injectKeyEventOnDisplay',
            'injectMotionEventOnDisplay',
        ]:
            self.assertIn(symbol, aosp_aidl)

        service_src = (ROOT / 'src/es/heir/phone/control/HeirControlBridgeService.java').read_text()
        self.assertIn('static final boolean CAPTURE_SECURE_LAYERS = false;', service_src)
        self.assertIn('PackageManager.MATCH_SYSTEM_ONLY', service_src)
        self.assertIn('hasSigningCertificate(', service_src)
        self.assertIn('isKeyguardLocked()', service_src)
        self.assertIn('isDeviceLocked()', service_src)
        self.assertIn('isUserUnlocked()', service_src)
        self.assertIn('es.heir.phone/es.heir.phone.control.HeirAccessibilityService', service_src)
        self.assertNotIn('//', service_src)

    def test_aidl_compiles_with_android_api36_and_policy_runs_on_jvm(self):
        self.assertTrue(API.exists(), 'Android API 36 android.jar required')
        aidl_bin = find_aidl_binary()
        expected_signer = json.loads(RELEASE_SIGNER.read_text())['signerSha256'].lower()
        self.assertRegex(expected_signer, r'^[0-9a-f]{64}$')

        with tempfile.TemporaryDirectory(prefix='heir-control-bridge-') as directory:
            tmp = Path(directory)
            gen_dir = tmp / 'gen'
            stub_dir = tmp / 'stubs'
            classes_dir = tmp / 'classes'
            gen_dir.mkdir()
            stub_dir.mkdir()
            classes_dir.mkdir()

            aidl_file = ROOT / 'aidl/es/heir/phone/control/IHeirControlBridge.aidl'
            subprocess.run(
                [str(aidl_bin), f'-I{ROOT / "aidl"}', f'-o{gen_dir}', str(aidl_file)],
                check=True,
                capture_output=True,
            )
            generated_aidl = gen_dir / 'es/heir/phone/control/IHeirControlBridge.java'
            self.assertTrue(generated_aidl.is_file())

            compile_files = [
                str(generated_aidl),
                str(ROOT / 'src/es/heir/phone/control/HeirControlBridgeService.java'),
            ]
            for rel, content in HIDDEN_API_STUBS.items():
                path = stub_dir / rel
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(content)
                compile_files.append(str(path))

            harness = tmp / 'BridgePolicyTest.java'
            harness.write_text(f'''
package es.heir.phone.control;

import android.hardware.display.DisplayManager;
import android.view.Display;
import android.view.KeyEvent;
import android.view.MotionEvent;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

public final class BridgePolicyTest {{
    private static void check(boolean condition, String label) {{
        if (!condition) {{
            throw new AssertionError("Failed: " + label);
        }}
    }}

    private static String toHex(byte[] bytes) {{
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {{
            sb.append(String.format("%02x", b & 0xff));
        }}
        return sb.toString();
    }}

    public static void main(String[] args) {{
        check(HeirControlBridgeService.PROTOCOL_VERSION == 2, "protocol version v2");
        check(!HeirControlBridgeService.CAPTURE_SECURE_LAYERS, "secure layers hardcoded false");
        check("{expected_signer}".equals(toHex(HeirControlBridgeService.HEIR_SIGNER_SHA256)),
                "signer digest matches release-signer.json");
        check(HeirControlBridgeService.HEIR_DEBUG_SIGNER_HEX.equals(
                toHex(HeirControlBridgeService.decodeHexDigest(
                        HeirControlBridgeService.HEIR_DEBUG_SIGNER_HEX))),
                "debug signer hex decodes cleanly");
        check(HeirControlBridgeService.isAuthorizedSigner(false, true, false),
                "user build accepts release signer");
        check(!HeirControlBridgeService.isAuthorizedSigner(false, false, true),
                "user build strictly rejects debug signer");
        check(HeirControlBridgeService.isAuthorizedSigner(true, false, true),
                "userdebug build accepts debug signer");
        check(!HeirControlBridgeService.isAuthorizedSigner(true, false, false),
                "userdebug build rejects unknown signer");
        check(HeirControlBridgeService.isAuthorizedCallerPackage("es.heir.phone", false),
                "core package authorized for automation RPCs");
        check(HeirControlBridgeService.isAuthorizedCallerPackage("es.heir.phone", true),
                "core package authorized for settings RPCs");
        check(!HeirControlBridgeService.isAuthorizedCallerPackage("es.heir.phone.os.settings", false),
                "native OS settings strictly blocked from capture/inject/virtual-display RPCs");
        check(HeirControlBridgeService.isAuthorizedCallerPackage("es.heir.phone.os.settings", true),
                "native OS settings authorized for metadata and accessibility toggle");
        check(!HeirControlBridgeService.isAuthorizedCallerPackage("es.heir.phone.os.overlay", true),
                "overlay package rejected by control bridge");
        check(!HeirControlBridgeService.isAuthorizedCallerPackage("es.heir.phone.native.assistant", true),
                "assistant package rejected by control bridge");
        check(!HeirControlBridgeService.isAuthorizedCallerPackage("com.evil.spoof", true),
                "third-party package rejected by control bridge");
        check(!HeirControlBridgeService.isAuthorizedCallerPackage(null, true),
                "null package rejected by control bridge");

        String talkback = "com.google.android.marvin.talkback/.TalkBackService";
        String heir = HeirControlBridgeService.HEIR_ACCESSIBILITY_COMPONENT;
        String enabled = HeirControlBridgeService.updateEnabledAccessibilityServices(talkback, true);
        check(enabled.equals(talkback + ":" + heir), "preserves TalkBack when enabling Heir");

        String deduped = HeirControlBridgeService.updateEnabledAccessibilityServices(
                talkback + ":es.heir.phone/.control.HeirAccessibilityService:" + heir, true);
        check(deduped.equals(talkback + ":" + heir), "deduplicates shorthand and full Heir entries");

        String disabled = HeirControlBridgeService.updateEnabledAccessibilityServices(enabled, false);
        check(disabled.equals(talkback), "disabling Heir leaves TalkBack untouched");

        check(HeirControlBridgeService.updateEnabledAccessibilityServices(heir, false).isEmpty(),
                "disabling sole Heir entry yields empty list");

        check(HeirControlBridgeService.isAllowedKeyCode(KeyEvent.KEYCODE_ENTER), "allows ENTER");
        check(HeirControlBridgeService.isAllowedKeyCode(KeyEvent.KEYCODE_DEL), "allows DEL");
        check(HeirControlBridgeService.isAllowedKeyCode(KeyEvent.KEYCODE_BACK), "allows BACK");
        check(!HeirControlBridgeService.isAllowedKeyCode(KeyEvent.KEYCODE_POWER), "blocks POWER");
        check(!HeirControlBridgeService.isAllowedKeyCode(KeyEvent.KEYCODE_HOME), "blocks HOME");
        check(!HeirControlBridgeService.isAllowedKeyCode(KeyEvent.KEYCODE_VOLUME_UP), "blocks VOLUME_UP");

        check(HeirControlBridgeService.isAllowedMotionAction(MotionEvent.ACTION_DOWN), "allows DOWN");
        check(HeirControlBridgeService.isAllowedMotionAction(MotionEvent.ACTION_MOVE), "allows MOVE");
        check(HeirControlBridgeService.isAllowedMotionAction(MotionEvent.ACTION_UP), "allows UP");
        check(HeirControlBridgeService.isAllowedMotionAction(MotionEvent.ACTION_CANCEL), "allows CANCEL");
        check(!HeirControlBridgeService.isAllowedMotionAction(MotionEvent.ACTION_OUTSIDE), "blocks OUTSIDE");

        check(HeirControlBridgeService.isValidCoordinate(10.5f, 20.0f), "valid coords");
        check(!HeirControlBridgeService.isValidCoordinate(-1.0f, 0.0f), "rejects negative X");
        check(!HeirControlBridgeService.isValidCoordinate(Float.NaN, 0.0f), "rejects NaN");

        check(HeirControlBridgeService.clampMaxWidth(100) == 360, "clamps min width");
        check(HeirControlBridgeService.clampMaxWidth(4096) == 1440, "clamps max width");
        check(HeirControlBridgeService.clampJpegQuality(10) == 40, "clamps min quality");
        check(HeirControlBridgeService.clampJpegQuality(100) == 85, "clamps max quality");

        int vdFlags = HeirControlBridgeService.virtualDisplayFlags();
        check((vdFlags & DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY) != 0, "vd own content only");
        check((vdFlags & HeirControlBridgeService.VIRTUAL_DISPLAY_FLAG_TRUSTED) != 0, "vd trusted flag");
        check((vdFlags & HeirControlBridgeService.VIRTUAL_DISPLAY_FLAG_SUPPORTS_TOUCH) != 0, "vd supports touch");
        check((vdFlags & DisplayManager.VIRTUAL_DISPLAY_FLAG_SECURE) == 0, "vd must never set SECURE flag");
        check((vdFlags & DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC) == 0, "vd must never be PUBLIC");

        check(HeirControlBridgeService.isTargetDisplayAllowed(Display.DEFAULT_DISPLAY, Set.of()),
                "allows default display");
        check(HeirControlBridgeService.isTargetDisplayAllowed(7, Set.of(7, 9)),
                "allows owned virtual display");
        check(!HeirControlBridgeService.isTargetDisplayAllowed(8, Set.of(7, 9)),
                "rejects unowned virtual display");
        check(!HeirControlBridgeService.isTargetDisplayAllowed(-1, Set.of(7)),
                "rejects negative displayId");

        check(Arrays.equals(
                HeirControlBridgeService.sortedDisplayIds(List.of(12, 3, 7)),
                new int[] {{ 3, 7, 12 }}),
                "sorts owned virtual display ids");

        check(HeirControlBridgeService.isValidVirtualDisplayName("phone-use_1"), "accepts slug name");
        check(!HeirControlBridgeService.isValidVirtualDisplayName(""), "rejects empty name");
        check(!HeirControlBridgeService.isValidVirtualDisplayName("../bad"), "rejects path-like name");

        check(HeirControlBridgeService.isValidVirtualDisplayGeometry(1080, 2400, 420), "accepts phone geometry");
        check(!HeirControlBridgeService.isValidVirtualDisplayGeometry(200, 2400, 420), "rejects tiny width");
        check(!HeirControlBridgeService.isValidVirtualDisplayGeometry(1080, 4000, 420), "rejects huge height");
        check(!HeirControlBridgeService.isValidVirtualDisplayGeometry(1080, 2400, 50), "rejects tiny dpi");

        check(HeirControlBridgeService.isBlockedLaunchTarget("com.android.settings", null),
                "blocks launching Settings on virtual display");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.android.permissioncontroller", null),
                "blocks launching PermissionController on virtual display");
        check(HeirControlBridgeService.isBlockedLaunchTarget("es.heir.phone", null),
                "blocks launching Heir approval host");
        check(HeirControlBridgeService.isBlockedLaunchTarget("es.heir.phone.native.assistant", null),
                "blocks launching native Ask Arthur");
        check(HeirControlBridgeService.isBlockedLaunchTarget("es.heir.phone.os.overlay", null),
                "blocks launching native Ask Arthur and Phone Use review surfaces");
        check(HeirControlBridgeService.isBlockedLaunchTarget("es.heir.phone.os.settings", null),
                "blocks launching privileged Heir OS Settings");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.android.vending", "BillingActivity"),
                "blocks Play billing activity");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.android.vending", "billingactivity"),
                "blocks Play billing activity case-insensitively");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.google.android.gms", "com.google.android.gms.AUTH.login"),
                "blocks GMS auth activity case-insensitively");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.android.credentialmanager", null),
                "blocks Android CredentialManager");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.android.vpndialogs", null),
                "blocks Android VPN confirmation dialogs");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.android.certinstaller", null),
                "blocks Android CertInstaller");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.android.keychain", null),
                "blocks Android KeyChain");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.android.managedprovisioning", null),
                "blocks Android ManagedProvisioning");
        check(HeirControlBridgeService.isBlockedLaunchTarget("org.keepassxc.android", null),
                "blocks KeePassXC");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.yubico.yubioath", null),
                "blocks Yubico Authenticator");
        check(HeirControlBridgeService.isBlockedLaunchTarget("com.beemdevelopment.aegis", null),
                "blocks Aegis Authenticator");
        check(!HeirControlBridgeService.isBlockedLaunchTarget("org.mozilla.firefox", "org.mozilla.fenix.HomeActivity"),
                "allows normal app launch");
        check(HeirControlBridgeService.isValidActivityClassName(".HomeActivity"), "allows relative activity");
        check(!HeirControlBridgeService.isValidActivityClassName("bad activity!"), "rejects malformed activity");

        System.out.println("PASS control-bridge compile and policy tests");
    }}
}}
''')
            compile_files.append(str(harness))

            subprocess.run(
                [
                    java_binary('javac'),
                    '--release', '17',
                    '-Xlint:all',
                    '-classpath', str(API),
                    '-d', str(classes_dir),
                    *compile_files,
                ],
                check=True,
                capture_output=True,
            )
            output = subprocess.check_output(
                [
                    java_binary('java'),
                    '-cp', f'{classes_dir}:{API}',
                    'es.heir.phone.control.BridgePolicyTest',
                ],
                text=True,
            )
            self.assertIn('PASS control-bridge compile and policy tests', output)

    def test_blocked_launch_packages_matches_heir_control_policy(self) -> None:
        bridge_src = (ROOT / 'src/es/heir/phone/control/HeirControlBridgeService.java').read_text()
        policy_src = (
            ROOT.parent.parent / 'android/heir-control/src/main/java/es/heir/phone/control/HeirControlPolicy.java'
        ).read_text()
        bridge_blocked = set(re.findall(r'blocked\.add\("([^"]+)"\);', bridge_src))
        policy_blocked = set(re.findall(r'blocked\.add\("([^"]+)"\);', policy_src))
        self.assertEqual(len(policy_blocked), 36)
        self.assertEqual(bridge_blocked, policy_blocked)


if __name__ == '__main__':
    unittest.main(verbosity=2)
