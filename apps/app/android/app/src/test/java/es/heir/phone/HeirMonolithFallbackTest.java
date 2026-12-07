// spec/app/account/billing.md, "Coming back from the browser, giving up on it, or waiting too long for it, confirms a checkout of this sign-in with Cloud and checks the plan; the return itself changes nothing"; spec/app/shell/index.md, "Story: Move between Home and the apps"
package es.heir.phone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import es.heir.phone.overlay.HeirFloatingOverlayService;
import es.heir.phone.overlay.HeirVoiceInteractionService;
import android.app.Application;
import android.content.Intent;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Verifies monolithic launcher fallbacks for unbound overlay Text Ask Arthur and cold Stripe billing returns. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
public final class HeirMonolithFallbackTest {
 @After public void clearPendingOffer() {
  MainActivity.clearPendingTextAskOfferForTest();
 }

 @Test public void unboundOverlayFallsBackToNonceVerifiedTextAsk() {
  Application app = RuntimeEnvironment.getApplication();
  assertFalse(HeirVoiceInteractionService.showActiveOverlay(app, "sense", null, true));
  assertTrue(HeirVoiceInteractionService.showOverlay(app, "sense", null, true));
  if (BuildConfig.HEIR_CORE_HEADLESS) {
   boolean startedOverlayService = false;
   for (Intent service = shadowOf(app).getNextStartedService(); service != null; service = shadowOf(app).getNextStartedService()) {
    if (service.getComponent() != null
     && HeirFloatingOverlayService.class.getName().equals(service.getComponent().getClassName())) {
     startedOverlayService = true;
     break;
    }
   }
   assertTrue("Headless core flavor must start HeirFloatingOverlayService", startedOverlayService);
   assertNull("Headless core flavor must not launch MainActivity", shadowOf(app).getNextStartedActivity());
   return;
  }
  Intent started = shadowOf(app).getNextStartedActivity();
  assertNotNull(started);
  assertEquals("es.heir.phone.TEXT_ASK", started.getAction());
  assertEquals(MainActivity.class.getName(), started.getComponent().getClassName());
  String nonce = started.getStringExtra("heir.textAsk");
  assertNotNull(nonce);
  assertTrue(MainActivity.hasPendingTextAskOffer(nonce));
 }

 @Test public void billingReturnRelaunchesMonolithWhenColdWithoutThinSettings() {
  String core = "es.heir.phone";
  String settings = "es.heir.phone.settings";
  assertEquals(settings, HeirBillingReturnActivity.resolveReturnPackage(settings, true, false, true, core));
  assertEquals(core, HeirBillingReturnActivity.resolveReturnPackage(settings, false, true, false, core));
  assertEquals(core, HeirBillingReturnActivity.resolveReturnPackage(null, false, true, true, core));
  assertEquals(settings, HeirBillingReturnActivity.resolveReturnPackage(null, false, false, true, core));
  assertEquals(core, HeirBillingReturnActivity.resolveReturnPackage(null, false, false, false, core));
  assertEquals(core, HeirBillingReturnActivity.resolveReturnPackage(core, true, false, false, core));
 }
}
