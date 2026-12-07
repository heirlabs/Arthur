package es.heir.phone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import es.heir.phone.ipc.HeirContextRegistryService;
import es.heir.phone.ipc.HeirSuitePolicy;
import java.util.List;
import org.junit.Test;

public final class HeirSiblingAppResolutionTest {
    @Test public void resolvesNativeFlagshipFirstThenThinFallbackForLogicalViews() {
        HeirSuitePolicy policy = HeirSuitePolicy.defaults();

        List<HeirSuitePolicy.AppRule> notes = HeirCorePluginDispatch.resolveLaunchCandidates(policy, "notes");
        assertEquals(2, notes.size());
        assertEquals("es.heir.phone.native.notes", notes.get(0).applicationId());
        assertEquals("es.heir.phone.notes", notes.get(1).applicationId());

        List<HeirSuitePolicy.AppRule> messages = HeirCorePluginDispatch.resolveLaunchCandidates(policy, "Messages");
        assertEquals(2, messages.size());
        assertEquals("es.heir.phone.native.messages", messages.get(0).applicationId());
        assertEquals("es.heir.phone.messages", messages.get(1).applicationId());

        List<HeirSuitePolicy.AppRule> phone = HeirCorePluginDispatch.resolveLaunchCandidates(policy, "phone");
        assertEquals(2, phone.size());
        assertEquals("es.heir.phone.native.phone", phone.get(0).applicationId());
        assertEquals("es.heir.phone.phone", phone.get(1).applicationId());

        List<HeirSuitePolicy.AppRule> assistant = HeirCorePluginDispatch.resolveLaunchCandidates(policy, "assistant");
        assertEquals(1, assistant.size());
        assertEquals("es.heir.phone.native.assistant", assistant.get(0).applicationId());
    }

    @Test public void preservesExactPackageIdsThinOnlyViewsAndRejectsUnknown() {
        HeirSuitePolicy policy = HeirSuitePolicy.defaults();

        List<HeirSuitePolicy.AppRule> explicitThin = HeirCorePluginDispatch.resolveLaunchCandidates(
            policy,
            "es.heir.phone.notes"
        );
        assertEquals(1, explicitThin.size());
        assertEquals("es.heir.phone.notes", explicitThin.get(0).applicationId());

        List<HeirSuitePolicy.AppRule> explicitNative = HeirCorePluginDispatch.resolveLaunchCandidates(
            policy,
            "es.heir.phone.native.notes"
        );
        assertEquals(1, explicitNative.size());
        assertEquals("es.heir.phone.native.notes", explicitNative.get(0).applicationId());

        List<HeirSuitePolicy.AppRule> calendar = HeirCorePluginDispatch.resolveLaunchCandidates(policy, "calendar");
        assertEquals(1, calendar.size());
        assertEquals("es.heir.phone.calendar", calendar.get(0).applicationId());

        assertTrue(HeirCorePluginDispatch.resolveLaunchCandidates(policy, "unknown-view").isEmpty());
        assertTrue(HeirCorePluginDispatch.resolveLaunchCandidates(policy, "   ").isEmpty());
        assertTrue(HeirCorePluginDispatch.resolveLaunchCandidates(null, "notes").isEmpty());
    }

    @Test public void authorizesOnlyOwnViewForPureNativeContextPublishers() {
        HeirSuitePolicy policy = HeirSuitePolicy.defaults();
        HeirSuitePolicy.AppRule nativeNotes = policy.ruleForPackage("es.heir.phone.native.notes");
        HeirSuitePolicy.AppRule nativeMessages = policy.ruleForPackage("es.heir.phone.native.messages");
        HeirSuitePolicy.AppRule thinNotes = policy.ruleForPackage("es.heir.phone.notes");
        HeirSuitePolicy.AppRule core = policy.ruleForPackage("es.heir.phone");

        assertTrue(HeirContextRegistryService.isViewAuthorizedForRule(nativeNotes, "notes"));
        assertTrue(HeirContextRegistryService.isViewAuthorizedForRule(nativeNotes, "Notes"));
        assertTrue(HeirContextRegistryService.isViewAuthorizedForRule(nativeNotes, "native_notes"));
        assertFalse(HeirContextRegistryService.isViewAuthorizedForRule(nativeNotes, "messages"));
        assertFalse(HeirContextRegistryService.isViewAuthorizedForRule(nativeMessages, "notes"));
        assertTrue(HeirContextRegistryService.isViewAuthorizedForRule(thinNotes, "Notes"));
        assertFalse(HeirContextRegistryService.isViewAuthorizedForRule(thinNotes, "Messages"));
        assertTrue(HeirContextRegistryService.isViewAuthorizedForRule(core, "notes"));
        assertFalse(HeirContextRegistryService.isViewAuthorizedForRule(nativeNotes, ""));
    }
}
