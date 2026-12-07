package es.heir.phone.thinapp;

import es.heir.phone.runtime.HeirBaseActivity;
import com.getcapacitor.Plugin;

/** Thin standalone Heir app activity binding a single Heir view flavor and its native plugins to {@link HeirBaseActivity}. */
public final class ThinAppActivity extends HeirBaseActivity {
    @Override protected String heirAppId() {
        return BuildConfig.HEIR_APP_ID;
    }

    @Override protected String heirViewName() {
        return BuildConfig.HEIR_VIEW;
    }

    @Override protected String heirSurfaceMode() {
        return BuildConfig.HEIR_SURFACE;
    }

    @Override protected void registerAppPlugins() {
        FlavorPlugins.register(this);
    }

    void registerThinPlugin(Class<? extends Plugin> pluginClass) {
        registerPlugin(pluginClass);
    }
}
