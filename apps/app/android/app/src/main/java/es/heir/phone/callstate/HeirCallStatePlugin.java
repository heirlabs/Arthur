package es.heir.phone;

import android.content.Context;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * AP-16 AC-19: Telecom's call state for the renderer (HeirCallState), and a "callState" event on each
 * Telephony change while the listener is registered. Read-only: nothing here places or ends a call.
 */
@CapacitorPlugin(name = "HeirCallState")
public final class HeirCallStatePlugin extends Plugin {
 private HeirCallStateWatch watch;

 public static boolean confirmedIdle(Context context) {
  return Boolean.FALSE.equals(HeirCallState.read(context).inCall);
 }

 @Override public void load() {
  super.load();
  watch = new HeirCallStateWatch(getContext(), () -> notifyListeners("callState", current(true)));
  watch.ensure();
 }

 /** The current reading; also retries the listener, so a phone-state grant after start is followed. */
 @PluginMethod public void callState(PluginCall call) {
  boolean watching = watch != null && watch.ensure();
  call.resolve(current(watching));
 }

 private JSObject current(boolean watching) {
  return payload(HeirCallState.read(getContext()), watching, HeirCallState.carrierReady(getContext()));
 }

 static JSObject payload(HeirCallState.Reading reading, boolean watching, Boolean carrier) {
  JSObject out = new JSObject();
  out.put("inCall", reading.inCall == null ? JSObject.NULL : reading.inCall);
  out.put("emergency", reading.emergency == null ? JSObject.NULL : reading.emergency);
  out.put("emergencyLive", reading.emergencyLive());
  out.put("watching", watching);
  if (carrier != null) out.put("carrier", carrier);
  return out;
 }

 @Override protected void handleOnResume() {
  super.handleOnResume();
  notifyListeners("callState", current(watch != null && watch.ensure()));
 }
 @Override protected void handleOnDestroy() { if (watch != null) watch.stop(); super.handleOnDestroy(); }
}
