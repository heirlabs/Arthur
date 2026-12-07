// spec/app/slack/index.md, "Android brings the owner back to the Slack surface that opened consent"; spec/app/slack/index.md, "When Slack hands its sign-in to Slack's own app, the launcher opens the waiting consent again once"
package es.heir.phone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import es.heir.phone.slack.HeirSlackCallbackActivity;
import android.content.Intent;
import android.net.Uri;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** Verifies HeirSlackReturnActivity scrubs callback URIs and returns focus to MainActivity. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
public class HeirSlackReturnActivityTest {
 @Test public void aCallbackWithoutAnOpeningIsScrubbedWithoutForegroundingHeir() {
  Intent callback = new Intent(Intent.ACTION_VIEW, Uri.parse("heiros://slack/oauth/callback?state=test-dummy-value-5&code=slack-code-1"));
  callback.putExtra("ignored", "value");
  HeirSlackReturnActivity activity = Robolectric.buildActivity(HeirSlackReturnActivity.class, callback).create().get();
  assertTrue(activity.isFinishing());
  assertNull(activity.getIntent().getData());
  assertNull(activity.getIntent().getExtras());
  assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
 }

 @Test public void onlyTheLauncherOpenLinkOrASlackHandoffCanForegroundWithoutConsent() {
  Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse("heiros://slack/open"));
  HeirSlackReturnActivity launcher = Robolectric.buildActivity(HeirSlackReturnActivity.class, new Intent(open)).create().get();
  Intent next = Shadows.shadowOf(launcher).getNextStartedActivity();
  assertNotNull(next);
  assertEquals(MainActivity.class.getName(), next.getComponent().getClassName());
  assertNull(next.getData());
  assertNull(next.getExtras());

  HeirSlackReturnActivity handoff = Robolectric.buildActivity(HeirSlackReturnActivity.class,
      new Intent(Intent.ACTION_VIEW, Uri.parse("slack://T0123456789/magic-login/sample"))).create().get();
  assertNull(handoff.getIntent().getData());
  Intent opened = Shadows.shadowOf(handoff).getNextStartedActivity();
  assertEquals(MainActivity.class.getName(), opened.getComponent().getClassName());
  assertNull(opened.getData());

  for (String address : List.of("heiros://slack/open?state=sample", "heiros://slack/open#fragment",
      "heiros://other/open", "https://slack/open")) {
   Intent refused = new Intent(Intent.ACTION_VIEW, Uri.parse(address));
   HeirSlackReturnActivity activity = Robolectric.buildActivity(HeirSlackReturnActivity.class, refused).create().get();
   assertTrue(activity.isFinishing());
   assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
  }

  HeirSlackCallbackActivity thin = Robolectric.buildActivity(HeirSlackCallbackActivity.class, open).create().get();
  assertTrue(thin.isFinishing());
  assertNull(Shadows.shadowOf(thin).getNextStartedActivity());
 }
}
