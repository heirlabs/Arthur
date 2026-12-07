// spec/app/account/signIn.md, "Story: Choose how to sign in"; spec/app/account/session.md, "Story: Hold the account signed in"
package es.heir.phone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import java.lang.reflect.Field;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Verifies HeirCore sign-in event wire payloads, failure normalization, and lazy host plugin initialization. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
public final class HeirCoreSignInWireTest {
    @Test public void observedSignInReceiptMatchesOsBridgesSchema() throws Exception {
        assertNull(HeirCorePluginDispatch.observedSignInReceipt(null));
        assertNull(HeirCorePluginDispatch.observedSignInReceipt("   "));

        JSONObject first = HeirCorePluginDispatch.observedSignInReceipt("cred-1");
        JSONObject second = HeirCorePluginDispatch.observedSignInReceipt("cred-2");
        assertNotNull(first);
        assertNotNull(second);
        assertTrue(first.getInt("request") > 0);
        assertTrue(first.getInt("attempt") > 0);
        assertTrue(second.getInt("request") > first.getInt("request"));
        assertTrue(second.getInt("attempt") > first.getInt("attempt"));
        assertEquals("signed-in-as", first.getString("verdict"));
        assertEquals("cred-1", first.getString("credentialId"));
        assertEquals("not-requested", first.getString("google"));
    }

    @Test public void subscribingToSignInHostDoesNotEagerlyLoadHeadlessPlugin() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        HeirCoreSignInHost host = HeirCoreSignInHost.shared(app);
        AutoCloseable sub = host.subscribe((eventName, data) -> {});
        try {
            Field plugin = HeirCoreSignInHost.class.getDeclaredField("plugin");
            plugin.setAccessible(true);
            assertNull(plugin.get(host));
        } finally {
            sub.close();
        }
    }

    @Test public void normalizesSignInHostFailureCodesToLowercaseWireValues() {
        assertEquals("rejected", HeirCoreSignInHost.normalizeWireFailureCode("Rejected", "rejected"));
        assertEquals("rejected", HeirCoreSignInHost.normalizeWireFailureCode("UNIMPLEMENTED", "rejected"));
        assertEquals("unavailable", HeirCoreSignInHost.normalizeWireFailureCode("Unavailable", "rejected"));
        assertEquals("unavailable", HeirCoreSignInHost.normalizeWireFailureCode("SignInUnavailable", "rejected"));
        assertEquals("wrong-code", HeirCoreSignInHost.normalizeWireFailureCode("wrong-code", "rejected"));
        assertEquals("google-unavailable", HeirCoreSignInHost.normalizeWireFailureCode("google-unavailable", "rejected"));
        assertEquals("unavailable", HeirCoreSignInHost.normalizeWireFailureCode("", "unavailable"));
        assertEquals("rejected", HeirCoreSignInHost.normalizeWireFailureCode("UnexpectedCode", "rejected"));
    }
}
