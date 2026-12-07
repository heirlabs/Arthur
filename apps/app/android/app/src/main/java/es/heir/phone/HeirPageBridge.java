// spec/app/shell/index.md, "Story: Open each app in its own task"
package es.heir.phone;

import android.os.Bundle;
import android.webkit.WebView;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContract;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.getcapacitor.Bridge;
import com.getcapacitor.CapConfig;
import com.getcapacitor.CapacitorWebView;
import com.getcapacitor.Plugin;
import com.getcapacitor.cordova.MockCordovaInterfaceImpl;
import com.getcapacitor.cordova.MockCordovaWebViewImpl;
import java.util.ArrayList;
import java.util.List;
import org.apache.cordova.ConfigXmlParser;
import org.apache.cordova.CordovaPreferences;
import org.apache.cordova.PluginManager;

/**
 * The one page of the launcher, which every window of Heir borrows in turn: what the plugins start or ask for opens
 * from the window holding the page, so a permission or a picker asked for in an app's own task stays in that task.
 */
final class HeirPageBridge extends Bridge {
 private static final List<ActivityResultLauncher<?>> REGISTERING = new ArrayList<>();
 private static int keys;
 private List<ActivityResultLauncher<?>> launchers;

 @SuppressWarnings("deprecation")
 private HeirPageBridge(AppCompatActivity owner, WebView page, List<Class<? extends Plugin>> plugins, MockCordovaInterfaceImpl cordova,
   PluginManager cordovaPlugins, CordovaPreferences preferences, CapConfig config) {
  super(owner, page, plugins, cordova, cordovaPlugins, preferences, config);
 }

 /** Builds the page in `owner`'s window as Capacitor's own builder does. */
 static HeirPageBridge create(AppCompatActivity owner, List<Class<? extends Plugin>> plugins, CapConfig config, Bundle state) {
  keys = 0;
  REGISTERING.clear();
  ConfigXmlParser parser = new ConfigXmlParser();
  parser.parse(owner.getApplicationContext());
  CordovaPreferences preferences = parser.getPreferences();
  preferences.setPreferencesBundle(owner.getIntent().getExtras());
  MockCordovaInterfaceImpl cordova = new MockCordovaInterfaceImpl(owner);
  if (state != null) cordova.restoreInstanceState(state);
  WebView page = owner.findViewById(com.getcapacitor.android.R.id.webview);
  MockCordovaWebViewImpl cordovaPage = new MockCordovaWebViewImpl(owner.getApplicationContext());
  cordovaPage.init(cordova, parser.getPluginEntries(), preferences, page);
  PluginManager cordovaPlugins = cordovaPage.getPluginManager();
  cordova.onCordovaInit(cordovaPlugins);
  HeirPageBridge bridge = new HeirPageBridge(owner, page, plugins, cordova, cordovaPlugins, preferences, config);
  bridge.launchers = new ArrayList<>(REGISTERING);
  REGISTERING.clear();
  if (page instanceof CapacitorWebView capacitorPage) capacitorPage.setBridge(bridge);
  bridge.setCordovaWebView(cordovaPage);
  if (state != null) bridge.restoreInstanceState(state);
  HeirPage.pageBuilt(bridge);
  return bridge;
 }

 /** The page has ended: its results go with it, so the registry the windows share holds nothing of it. */
 void release() {
  for (ActivityResultLauncher<?> launcher : launchers) launcher.unregister();
  launchers.clear();
 }

 @Override public AppCompatActivity getActivity() {
  MainActivity holder = HeirPage.holder();
  return holder != null ? holder : super.getActivity();
 }

 @Override public <I, O> ActivityResultLauncher<I> registerForActivityResult(@NonNull ActivityResultContract<I, O> contract,
   @NonNull ActivityResultCallback<O> callback) {
  ActivityResultLauncher<I> launcher = HeirResults.REGISTRY.register("heir.page#" + ++keys, contract, callback);
  (launchers == null ? REGISTERING : launchers).add(launcher);
  return launcher;
 }
}
