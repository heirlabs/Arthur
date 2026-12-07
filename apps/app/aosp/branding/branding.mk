# Heir product visuals and navigation policy; retain factory hardware overlays.
heir_branding_dir := $(patsubst %/,%,$(dir $(lastword $(MAKEFILE_LIST))))
# Preserve secure-camera defaults when the staged secure-camera overlay is present.
ifneq ($(wildcard vendor/heiros/secure-camera/overlay),)
PRODUCT_ENFORCE_RRO_EXCLUDED_OVERLAYS += vendor/heiros/secure-camera/overlay
endif
PRODUCT_PACKAGES += HeirFrameworkOverlay HeirSystemUIOverlay HeirSettingsOverlay HeirSettingsProviderOverlay HeirNavigationOverlay
PRODUCT_PRODUCT_PROPERTIES += ro.boot.vendor.overlay.theme=com.android.internal.systemui.navbar.gestural
# LatinIME private style attributes are compiled inside the keyboard APK.
PRODUCT_PACKAGE_OVERLAYS += $(heir_branding_dir)/keyboard-overlay
PRODUCT_ENFORCE_RRO_EXCLUDED_OVERLAYS += $(heir_branding_dir)/keyboard-overlay
ifneq ($(wildcard $(heir_branding_dir)/generated/bootanimation.zip),)
PRODUCT_COPY_FILES += \
    $(heir_branding_dir)/generated/bootanimation.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimation.zip \
    $(heir_branding_dir)/generated/bootanimation.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimation-dark.zip
endif
