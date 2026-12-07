# Heir Sense image policy

This bundle adds private `system_ext` policy for `heir_stallion_phone` only.
`heir-sense-policy.patch` modifies `build/make/core/board_config.mk` after the
locked stallion BoardConfig is loaded. Apply it to the verified AOSP build copy
at the revision recorded in `manifest.json`, then admit it as
`--applied-build-patch heir-sense-policy`. Copy the admitted Heir staging
output to `vendor/heiros` using the regular image build process. When the
listener APK is present, the board requires the complete policy directory.

Staging verifies that the public release certificate matches the admitted
launcher and listener signer. It writes a certificate-and-package-scoped
`mac_permissions.xml` in `listener/sepolicy`. A private `seapp_contexts` entry
selects `heir_sense_app` for that label, package and privileged install. The
app uses Android's baseline app domain, its own private data type and explicit
service lookups for consent UI, notifications, AppOps and audio capture. The
policy denies direct network socket creation and does not add network, broad
privileged-app, platform-app or audio HAL domain membership.

The pinned CP2A release and its inherited configs leave
`android.content.pm.ignore_mac_permissions_package` disabled (`false`). Because `HeirOS`
and `HeirSense` currently share `heiros_app.x509.pem`, a `<package>` stanza is required
in `mac_permissions.xml`; if `ignore_mac_permissions_package` were ever enabled, `HeirSense`
would silently fall back to network-capable `priv_app`. Assert `ignore_mac_permissions_package=false`
at build time, verify the built policy and installed process/data contexts on-device, and plan
a dedicated signing key for `HeirSense` in the next offline key ceremony so `seapp_contexts`
does not depend on `<package>` scoping. Host staging tests cover the source and build-selection
contract. G7 requires an enforcing build and on-device evidence, including the microphone and
indicator checks under the dedicated domain.
