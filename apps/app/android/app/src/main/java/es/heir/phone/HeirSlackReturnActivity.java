// spec/app/slack/index.md, "Android brings the owner back to the Slack surface that opened consent"
package es.heir.phone;

import es.heir.phone.slack.HeirSlackCallbackActivity;
import android.app.Activity;

/** The launcher can also be opened with the credential-free link on the hosted Slack help page. */
public final class HeirSlackReturnActivity extends HeirSlackCallbackActivity {
 @Override protected Class<? extends Activity> homeForOpenLink() { return MainActivity.class; }
}
