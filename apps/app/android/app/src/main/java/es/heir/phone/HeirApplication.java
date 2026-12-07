// spec/agent/index.md, "Story: Run Heir's agent on the phone"; spec/app/platform/index.md, "Story: Hear what my agent tells me on my phone"; spec/app/platform/adoption.md, "Background work the earlier Heir queued under a worker this Heir does not ship never runs: at every start the phone cancels that work, and only that"
package es.heir.phone;

import es.heir.phone.localllm.HeirLocalInferenceHost;
import ai.eliza.os.agent.AgentService;
import ai.eliza.plugins.signin.CredentialPolicy.Notice;
import ai.eliza.plugins.signin.CredentialReader;
import ai.eliza.plugins.signin.DeviceCustody;
import android.app.Application;

public final class HeirApplication extends Application {
 private CredentialReader.Subscription listening;

 @Override protected void attachBaseContext(android.content.Context base) {
  super.attachBaseContext(base);
  HeirResetPlugin.RESET.admitBeforeStartup(base, getProcessName());
  if (!android.os.Process.isIsolated() && !HeirResetPlugin.RESET.isRecoveryProcess(base, getProcessName())) LauncherUpdateCoordinator.configureOnBoot(base);
 }

 @Override public void onCreate() {
  super.onCreate();
  if (android.os.Process.isIsolated() || HeirResetPlugin.RESET.isRecoveryProcess(this, getProcessName())) return;
  boolean main = getPackageName().equals(getProcessName());
  if (main) HeirEarlier.retireWork(this);
  if (main) LauncherUpdateScheduler.ensureScheduled(this);
  if (main) HeirLegacyAgentArchive.putBack(this);
  if (main) LegacyMessagingGrants.erase(this);
  HeirAgentCredentials credentials = new HeirAgentCredentials(this);
  AgentService.useCredentials(DeviceCustody.agentCredentials(this, BuildConfig.CLOUD_API_ORIGIN));
  if (main) AgentService.useGoogleBroker(DeviceCustody.googleBroker(this, BuildConfig.CLOUD_API_ORIGIN));
  CredentialReader reader = credentials.reader();
  HostedDigestDelivery digests = main ? HostedDigestDelivery.start(this, reader) : null;
  InboxNoticeDelivery inbox = main ? InboxNoticeDelivery.get(this) : null;
  if (inbox != null) inbox.resume();
  listening = reader.listen(notice -> {
   if (main) HeirNotificationOwner.observe(this, reader, notice);
   if (main) HeirAgentNoticesPlugin.observe(this, reader, notice);
   if (digests != null) digests.custodyChanged(notice);
   if (inbox != null && (notice instanceof Notice.Announce || notice instanceof Notice.SignedOutNotice || notice instanceof Notice.ExpiredNotice)) inbox.resume();
   if (HeirAgentService.shouldUseLocalRunner(this)) {
    AgentService.stop(this);
   } else {
    HeirLocalAgentRunner.shared(this).stop();
    AgentService.credentialChanged(this);
   }
  });
  if (main) HeirNotificationOwner.observe(this, reader, null);
  if (main) HeirAgentNoticesPlugin.observe(this, reader, null);
  if (main && BuildConfig.HEIR_CORE_HEADLESS) {
   es.heir.phone.overlay.HeirFloatingOverlayController.shared(this);
  }
  HeirNotificationChannels.describe(this);
 }

 @Override public void onTrimMemory(int level) {
  super.onTrimMemory(level);
  String processName = getProcessName();
  if (!android.os.Process.isIsolated()
   && !HeirResetPlugin.RESET.isRecoveryProcess(this, processName)
   && (processName == null || processName.isEmpty() || getPackageName().equals(processName))) {
   if (HeirLocalInferenceHost.shared(this).onTrimMemory(level)) {
    HeirAgentService.releaseSpeechForMemoryPressure("trim_memory_" + level);
   }
  }
 }
}
