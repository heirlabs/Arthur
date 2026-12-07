# Heir NEXT pure native Kotlin + Jetpack Compose Material 3 APK suite.
heir_native_suite_dir := $(patsubst %/,%,$(dir $(lastword $(MAKEFILE_LIST))))

PRODUCT_PACKAGES += \
    HeirOsSettings \
    HeirOverlay \
    HeirAssistant \
    HeirNativePhone \
    HeirMessages \
    HeirNotes \
    HeirNativeSuitePrivappPermissions
