heir_control_bridge_dir := $(patsubst %/,%,$(dir $(lastword $(MAKEFILE_LIST))))
PRODUCT_PACKAGES += \
    HeirControlBridge \
    HeirControlBridgePrivappPermissions
SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS += $(heir_control_bridge_dir)/sepolicy
