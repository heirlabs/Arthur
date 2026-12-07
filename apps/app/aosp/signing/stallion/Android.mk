LOCAL_PATH := $(call my-dir)
ifeq ($(TARGET_PRODUCT),heir_stallion_phone)
$(call add-radio-file,heir-stallion-stock-firmware.avbmeta)
$(PRODUCT_OUT)/vbmeta.img: $(LOCAL_PATH)/heir-stallion-stock-firmware.avbmeta
endif
