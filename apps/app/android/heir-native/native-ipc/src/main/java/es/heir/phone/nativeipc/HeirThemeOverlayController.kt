package es.heir.phone.nativeipc

import es.heir.phone.nativeui.theme.HeirThemeMode
import es.heir.phone.nativeui.theme.HeirThemeRegistry
import es.heir.phone.nativeui.theme.HeirThemeSync
import es.heir.phone.themebridge.HeirThemeBridge
import es.heir.phone.themebridge.HeirThemeCatalog
import android.content.Context
import android.os.Process
import android.os.UserHandle

/**
 * Full-OS theme & navigation RRO controller delegating directly to Phase 1's [HeirThemeBridge]
 * and [HeirThemeCatalog], persisting user selection durably in `heir_os_settings_prefs`, and
 * querying real Android `OverlayManager` overlay states on API 36.
 */
class HeirThemeOverlayController(
    private val backend: OverlayBackend,
    private val prefs: SettingsPreferenceStore = InMemorySettingsPreferenceStore(),
    private val phase1Bridge: HeirThemeBridge? = null,
    private val onThemeChanged: (HeirThemeMode) -> Unit = {},
) {
    companion object {
        const val KEY_THEME_MODE: String = SettingsPreferenceStore.KEY_THEME_MODE
        const val KEY_NAV_MODE: String = SettingsPreferenceStore.KEY_NAV_MODE

        fun createAndroid(
            context: Context,
            prefs: SettingsPreferenceStore = AndroidSettingsPreferenceStore(context),
        ): HeirThemeOverlayController {
            val appContext = context.applicationContext
            val bridge = HeirThemeBridge(appContext)
            return HeirThemeOverlayController(
                backend = AndroidReflectionOverlayBackend(appContext),
                prefs = prefs,
                phase1Bridge = bridge,
                onThemeChanged = { HeirThemeSync.notifyThemeChanged(appContext) },
            )
        }
    }

    interface OverlayBackend {
        fun isSupported(): Boolean
        fun isOverlayEnabled(overlayPackage: String): Boolean = false
        fun setEnabledExclusiveInCategory(overlayPackage: String): Boolean
    }

    /** Backwards-compatible adapter for unit tests providing a string key/value store. */
    interface KeyValueStore {
        fun getString(key: String, defaultValue: String): String
        fun putString(key: String, value: String)
    }

    constructor(
        backend: OverlayBackend,
        store: KeyValueStore,
    ) : this(
        backend = backend,
        prefs = object : SettingsPreferenceStore {
            override fun getString(key: String, defaultValue: String): String = store.getString(key, defaultValue)
            override fun putString(key: String, value: String) = store.putString(key, value)
            override fun getBoolean(key: String, defaultValue: Boolean): Boolean = defaultValue
            override fun putBoolean(key: String, value: Boolean) {}
            override fun getStringSet(key: String, defaultValue: Set<String>): Set<String> = defaultValue
            override fun putStringSet(key: String, values: Set<String>) {}
        },
        phase1Bridge = HeirThemeBridge(
            object : HeirThemeBridge.OverlayBackend {
                override fun isSupported(): Boolean = backend.isSupported()
                override fun setEnabledExclusiveInCategory(overlayPackage: String): Boolean =
                    backend.setEnabledExclusiveInCategory(overlayPackage)
                override fun applySystemPolarity(dark: Boolean, seedHex: String) {}
            },
            object : HeirThemeBridge.StateStore {
                override fun getString(key: String, fallback: String): String = store.getString(key, fallback)
                override fun putString(key: String, value: String) = store.putString(key, value)
            },
        ),
    )

    /** Read the current [ThemesAndNavState] snapshot including live `OverlayManager` status. */
    fun currentState(): ThemesAndNavState {
        val savedTheme = HeirThemeMode.fromId(
            prefs.getString(KEY_THEME_MODE, HeirThemeMode.MaterialYou.id),
        ) ?: HeirThemeMode.MaterialYou
        val savedNav = NavPolicyMode.fromId(
            prefs.getString(KEY_NAV_MODE, NavPolicyMode.STOCK_RECENTS.id),
        )
        val supported = backend.isSupported()
        val targets = buildRroTargets(savedTheme, supported)
        val activeCount = targets.count { it.enabledInOverlayManager }
        return ThemesAndNavState(
            activeThemeMode = savedTheme,
            activeNavMode = savedNav,
            osOverlaysSupported = supported,
            activeSystemOverlayCount = activeCount,
            persistedPrefsName = SettingsPreferenceStore.PREFS_NAME,
            rroTargets = targets,
        )
    }

    /**
     * Switch the active theme mode immediately and persist durably.
     *
     * When a curated OKLCH pack is selected and AOSP RRO overlays are present, delegates atomic
     * 4-target activation + rollback directly to Phase 1's [HeirThemeBridge.applyTheme].
     */
    fun selectTheme(mode: HeirThemeMode, localOnly: Boolean = false): ThemesAndNavState {
        val current = currentState()
        val supported = current.osOverlaysSupported
        if (localOnly && supported) return current
        val previous = current.activeThemeMode
        if (supported && mode.isCuratedPack) {
            val bridge = phase1Bridge
            if (bridge != null) {
                val bridgeResult = runCatching { bridge.applyTheme(mode.id) }.getOrNull()
                if (bridgeResult != null && !bridgeResult.optBoolean("ok", false)) {
                    return currentState()
                }
            } else {
                val targetSpec = HeirThemeCatalog.findPack(mode.id)
                val prevSpec = HeirThemeCatalog.findPack(previous.id)
                if (targetSpec != null) {
                    val targetOverlays = targetSpec.allOverlayPackages()
                    val prevOverlays = prevSpec?.allOverlayPackages()
                    val applied = mutableListOf<Int>()
                    for (index in targetOverlays.indices) {
                        val ok = runCatching {
                            backend.setEnabledExclusiveInCategory(targetOverlays[index])
                        }.getOrDefault(false)
                        if (!ok) {
                            if (prevOverlays != null) {
                                for (rollbackIdx in applied.asReversed()) {
                                    runCatching {
                                        backend.setEnabledExclusiveInCategory(prevOverlays[rollbackIdx])
                                    }
                                }
                            }
                            return currentState()
                        }
                        applied.add(index)
                    }
                }
            }
        }
        prefs.putString(KEY_THEME_MODE, mode.id)
        onThemeChanged(mode)
        return currentState()
    }

    /** Switch between Stock Android gestures and Focused Home & Back via Phase 1's [HeirThemeBridge]. */
    fun selectNavMode(mode: NavPolicyMode): ThemesAndNavState {
        if (backend.isSupported()) {
            val bridge = phase1Bridge
            if (bridge != null) {
                val result = runCatching { bridge.setNavigationMode(mode.id) }.getOrNull()
                if (result != null && !result.optBoolean("ok", false)) {
                    return currentState()
                }
            } else {
                val ok = runCatching {
                    backend.setEnabledExclusiveInCategory(mode.overlayPackage)
                }.getOrDefault(false)
                if (!ok) return currentState()
            }
        }
        prefs.putString(KEY_NAV_MODE, mode.id)
        return currentState()
    }

    private fun buildRroTargets(mode: HeirThemeMode, osOverlaysSupported: Boolean): List<RroTargetStatus> {
        val catalogSpec = HeirThemeCatalog.findPack(mode.id)
        val palette = HeirThemeRegistry.paletteFor(mode)
        if (catalogSpec == null || palette == null) {
            return listOf(
                RroTargetStatus("systemui", "SystemUI", "com.android.systemui", "Monet Dynamic Color", true, true),
                RroTargetStatus("launcher3", "Launcher3", "com.android.launcher3", "Monet Dynamic Color", true, true),
                RroTargetStatus("settings", "Settings", "com.android.settings", "Monet Dynamic Color", true, true),
                RroTargetStatus("framework", "framework-res", "android", "Monet Dynamic Color", true, true),
            )
        }
        return listOf(
            RroTargetStatus(
                targetKey = "systemui",
                displayName = "SystemUI",
                targetPackage = "com.android.systemui",
                overlayPackage = catalogSpec.systemUiOverlay(),
                activeOnSystem = osOverlaysSupported,
                enabledInOverlayManager = osOverlaysSupported && backend.isOverlayEnabled(catalogSpec.systemUiOverlay()),
            ),
            RroTargetStatus(
                targetKey = "launcher3",
                displayName = "Launcher3",
                targetPackage = "com.android.launcher3",
                overlayPackage = catalogSpec.launcher3Overlay(),
                activeOnSystem = osOverlaysSupported,
                enabledInOverlayManager = osOverlaysSupported && backend.isOverlayEnabled(catalogSpec.launcher3Overlay()),
            ),
            RroTargetStatus(
                targetKey = "settings",
                displayName = "Settings",
                targetPackage = "com.android.settings",
                overlayPackage = catalogSpec.settingsOverlay(),
                activeOnSystem = osOverlaysSupported,
                enabledInOverlayManager = osOverlaysSupported && backend.isOverlayEnabled(catalogSpec.settingsOverlay()),
            ),
            RroTargetStatus(
                targetKey = "framework",
                displayName = "framework-res",
                targetPackage = "android",
                overlayPackage = catalogSpec.frameworkOverlay(),
                activeOnSystem = osOverlaysSupported,
                enabledInOverlayManager = osOverlaysSupported && backend.isOverlayEnabled(catalogSpec.frameworkOverlay()),
            ),
        )
    }

    private class AndroidReflectionOverlayBackend(private val context: Context) : OverlayBackend {
        override fun isSupported(): Boolean =
            queryOverlayInfo(HeirThemeCatalog.findPack(HeirThemeCatalog.DEFAULT_THEME_ID).frameworkOverlay()) != null

        override fun isOverlayEnabled(overlayPackage: String): Boolean {
            val info = queryOverlayInfo(overlayPackage) ?: return false
            return try {
                val isEnabled = info.javaClass.getMethod("isEnabled")
                (isEnabled.invoke(info) as? Boolean) ?: false
            } catch (_: Throwable) {
                false
            }
        }

        override fun setEnabledExclusiveInCategory(overlayPackage: String): Boolean {
            val manager = resolveOverlayManager() ?: return false
            return try {
                val method = manager.javaClass.getMethod(
                    "setEnabledExclusiveInCategory",
                    String::class.java,
                    UserHandle::class.java,
                )
                method.invoke(manager, overlayPackage, Process.myUserHandle())
                true
            } catch (_: Throwable) {
                false
            }
        }

        private fun queryOverlayInfo(overlayPackage: String): Any? {
            val manager = resolveOverlayManager() ?: return null
            return try {
                val method = manager.javaClass.getMethod(
                    "getOverlayInfo",
                    String::class.java,
                    UserHandle::class.java,
                )
                method.invoke(manager, overlayPackage, Process.myUserHandle())
            } catch (_: Throwable) {
                null
            }
        }

        private fun resolveOverlayManager(): Any? = try {
            val omClass = Class.forName("android.content.om.OverlayManager")
            context.getSystemService(omClass)
        } catch (_: Throwable) {
            null
        }
    }
}
