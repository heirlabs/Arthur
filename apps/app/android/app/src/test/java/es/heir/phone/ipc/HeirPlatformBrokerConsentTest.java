// spec/app/settings/preferences.md, "The agent is launched allowed to change Gmail and Calendar exactly as the phone last read or saved, allowed neither once it could not read them, and Heir says nothing of it before the first answer"; spec/agent/index.md, "The agent changes the owner's mail and calendar through Google only where the launch consents, and the pack's host file consents to neither"
package es.heir.phone.ipc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import es.heir.phone.HeirAgentService;
import es.heir.phone.HeirCorePluginDispatch;
import es.heir.phone.HeirLocalAgentRunner;
import es.heir.phone.ipc.HeirIpcContract;
import es.heir.phone.ipc.HeirSuitePolicy;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Verifies {@link HeirPlatformBrokerService#keepGoogleConsent(boolean, boolean)} delegates to
 * {@link HeirAgentService#keep} so consent persistence and zero-cloud local runner restarts stay unified.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class HeirPlatformBrokerConsentTest {
    private Application app;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        HeirAgentService.stopAgent(app);
        HeirPreferencesProvider.writeForCore(app, HeirIpcContract.KEY_LLM_MODE, "cloud");
        app.getSharedPreferences("heir-agent", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @After
    public void tearDown() {
        HeirAgentService.stopAgent(app);
        HeirPreferencesProvider.writeForCore(app, HeirIpcContract.KEY_LLM_MODE, "cloud");
        app.getSharedPreferences("heir-agent", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test
    public void brokerKeepGoogleConsentPersistsThroughHeirAgentServiceInLocalMode() {
        assertTrue(HeirPreferencesProvider.writeForCore(app, HeirIpcContract.KEY_LLM_MODE, "local"));
        HeirAgentService.startAgent(app);
        HeirLocalAgentRunner runner = HeirLocalAgentRunner.shared(app);
        assertTrue(runner.isActive());

        HeirPlatformBrokerService broker = Robolectric.buildService(HeirPlatformBrokerService.class).get();
        assertTrue(broker.keepGoogleConsent(true, false));

        SharedPreferences prefs = app.getSharedPreferences("heir-agent", Context.MODE_PRIVATE);
        assertTrue(prefs.getBoolean("google-gmail-changes", false));
        assertFalse(prefs.getBoolean("google-calendar-edits", true));
        assertTrue("Broker consent update in local mode must keep local runner active", runner.isActive());
    }

    @Test
    public void brokerLocalLlmEvictAllowsCoreAndSettingsAndRefusesUnprivilegedApps() throws Exception {
        HeirSuitePolicy policy = HeirSuitePolicy.defaults();
        assertTrue(HeirAgentBrokerService.isLocalLlmEvictAllowed(policy, HeirIpcContract.CORE_PACKAGE));
        assertTrue(HeirAgentBrokerService.isLocalLlmEvictAllowed(policy, "es.heir.phone.settings"));
        assertTrue(HeirAgentBrokerService.isLocalLlmEvictAllowed(policy, "es.heir.phone.os.settings"));
        assertFalse(HeirAgentBrokerService.isLocalLlmEvictAllowed(policy, "es.heir.phone.notes"));
        assertFalse(HeirAgentBrokerService.isLocalLlmEvictAllowed(policy, "com.evil.app"));
        assertFalse(HeirAgentBrokerService.isLocalLlmEvictAllowed(policy, null));

        for (String method : new String[] {"avfStatus", "launchLinuxTerminal"}) {
            JSONObject refused = new JSONObject(HeirCorePluginDispatch.invokeSyncJson(app, policy, "HeirLocalLlm", method, "{}"));
            assertFalse(refused.getBoolean("ok"));
            assertEquals("UNSUPPORTED_METHOD", refused.getString("error"));
        }
    }

    @Test
    public void corePluginDispatchServesLocalLlmStatusModeAndUnloadForOsSettingsPolicy() throws Exception {
        HeirSuitePolicy policy = HeirSuitePolicy.defaults();
        assertTrue(policy.isKnownPackage("es.heir.phone.os.settings"));

        JSONObject statusEnv = new JSONObject(
            HeirCorePluginDispatch.invokeSyncJson(app, policy, "HeirLocalLlm", "status", "{}")
        );
        assertTrue(statusEnv.getBoolean("ok"));
        JSONObject status = statusEnv.getJSONObject("result");
        assertTrue(status.getJSONArray("models").length() > 0);
        assertTrue(status.has("mode"));
        assertTrue(status.has("deviceRamMb"));
        assertTrue(status.has("freeDiskMb"));

        JSONObject setLocal = new JSONObject(
            HeirCorePluginDispatch.invokeSyncJson(app, policy, "HeirLocalLlm", "setMode", "{\"mode\":\"local\"}")
        );
        assertTrue(setLocal.getBoolean("ok"));
        assertEquals("local", setLocal.getJSONObject("result").getString("mode"));

        JSONObject unload = new JSONObject(
            HeirCorePluginDispatch.invokeSyncJson(app, policy, "HeirLocalLlm", "unload", "{}")
        );
        assertTrue(unload.getBoolean("ok"));
        assertEquals("idle", unload.getJSONObject("result").getString("activeStatus"));

        JSONObject invalidMode = new JSONObject(
            HeirCorePluginDispatch.invokeSyncJson(app, policy, "HeirLocalLlm", "setMode", "{\"mode\":\"auto\"}")
        );
        assertFalse(invalidMode.getBoolean("ok"));
        assertEquals("INVALID_MODE", invalidMode.getString("error"));

        JSONObject restoreCloud = new JSONObject(
            HeirCorePluginDispatch.invokeSyncJson(app, policy, "HeirLocalLlm", "setMode", "{\"mode\":\"cloud\"}")
        );
        assertTrue(restoreCloud.getBoolean("ok"));
    }

    @Test
    public void brokerTargetBuilderAndEnvelopeValidationRejectTraversalAndInvalidInputs() {
        assertEquals("/api/v1/user", HeirPlatformBrokerService.buildTarget("/api/v1/user", "{}"));
        assertEquals("/api/v1/maps/routes?q=a+b", HeirPlatformBrokerService.buildTarget("/api/v1/maps/routes", "{\"q\":\"a b\"}"));
        assertEquals(null, HeirPlatformBrokerService.buildTarget("/api/v1/maps/../user", "{}"));
        assertEquals(null, HeirPlatformBrokerService.buildTarget("/api/v1/maps/%252e%252e/user", "{}"));
        assertEquals(null, HeirPlatformBrokerService.buildTarget("/api/v1/user#frag", "{}"));
        assertEquals(null, HeirPlatformBrokerService.buildTarget("/api/v1/user", "{\"k\":null}"));
        assertEquals(null, HeirPlatformBrokerService.buildTarget("/api/v1/user", "{\"k\":{\"nested\":1}}"));

        assertTrue(HeirAgentBrokerService.isValidRequestEnvelope("call-1", "GET"));
        assertFalse(HeirAgentBrokerService.isValidRequestEnvelope("", "GET"));
        assertFalse(HeirAgentBrokerService.isValidRequestEnvelope("   ", "GET"));
        assertFalse(HeirAgentBrokerService.isValidRequestEnvelope(null, "GET"));
        assertFalse(HeirAgentBrokerService.isValidRequestEnvelope("call-1", ""));
        assertFalse(HeirAgentBrokerService.isValidRequestEnvelope("call-1", null));
    }
}
