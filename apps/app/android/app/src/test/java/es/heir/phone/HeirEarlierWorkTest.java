// spec/app/platform/adoption.md, "Background work the earlier Heir queued under a worker this Heir does not ship never runs: at every start the phone cancels that work, and only that"
package es.heir.phone;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Configuration;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import androidx.work.testing.SynchronousExecutor;
import androidx.work.testing.WorkManagerTestInitHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
public final class HeirEarlierWorkTest {
 /** Stands in for a worker the earlier Heir shipped: its work carries that worker's class name as the work manager tagged it. */
 public static final class EarlierWorker extends Worker {
  public EarlierWorker(@NonNull Context context, @NonNull WorkerParameters parameters) { super(context, parameters); }

  @NonNull @Override public Result doWork() { return Result.success(); }
 }

 private static List<String> cancelled(WorkManager work, List<String> names) throws Exception {
  List<String> found = new ArrayList<>();
  for (String name : names) if (work.getWorkInfosForUniqueWork(name).get().get(0).getState() == WorkInfo.State.CANCELLED) found.add(name);
  return found;
 }

 @Test public void theEarlierHeirsWorkIsCancelledAndThisHeirsMailAndHostedChecksAreKept() throws Exception {
  Context context = RuntimeEnvironment.getApplication();
  WorkManagerTestInitHelper.initializeTestWorkManager(context, new Configuration.Builder().setExecutor(new SynchronousExecutor()).build());
  WorkManager work = WorkManager.getInstance(context);
  work.enqueueUniqueWork("heir-delete-window", ExistingWorkPolicy.REPLACE, new OneTimeWorkRequest.Builder(EarlierWorker.class)
   .addTag("es.heir.phone.DeletionWorker").setInitialDelay(1, TimeUnit.HOURS).build());
  work.enqueueUniquePeriodicWork("heir-notes-trash-backstop", ExistingPeriodicWorkPolicy.KEEP, new PeriodicWorkRequest.Builder(EarlierWorker.class, 6, TimeUnit.HOURS)
   .addTag("es.heir.phone.HeirNoteAudioPlugin$NotesTrashBackstopWorker").setInitialDelay(1, TimeUnit.HOURS).build());
  work.enqueueUniqueWork("heir-source-renewal-s1", ExistingWorkPolicy.REPLACE, new OneTimeWorkRequest.Builder(EarlierWorker.class)
   .addTag("es.heir.phone.HostedDeliveryWorker").setInitialDelay(1, TimeUnit.HOURS).build());
  GmailDeliveryWorker.schedule(context, "g1");
  HostedDigestWorker.schedule(context, "a1");

  HeirEarlier.retireWork(context);

  List<String> earlier = List.of("heir-delete-window", "heir-notes-trash-backstop", "heir-source-renewal-s1");
  List<String> own = List.of("heir-gmail-periodic", "heir-gmail-catchup:g1", "heir-hosted-results-periodic", "heir-hosted-results-catchup");
  assertEquals(List.of(earlier, List.of()), List.of(cancelled(work, earlier), cancelled(work, own)));
 }
}
