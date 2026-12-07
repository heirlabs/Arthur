/**
 * Owner issue 4: a call keeps going when the owner leaves Heir's call screen, so the WebView shows
 * an ongoing-call bar over every Heir view (apps/app/src/runtime/ongoing-call.ts). This plugin tells
 * it which of {@link HeirInCallService}'s calls are live, their state and connect time, and an
 * {@code ongoingCall} event on each change. It reports no number or name.
 *
 * Its two actions are the call screen's own: {@code showCall} opens {@link HeirCallActivity} on the
 * call, as the call notice does, and {@code endCall} declines a ringing call or disconnects any other,
 * as the call screen's Decline and End do. Both act only on a call Telecom still has; nothing here
 * places a call. Registered only on the verified image, with the dialer role's InCallService.
 */
package es.heir.phone;

import android.content.Intent;
import android.telecom.Call;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "HeirOngoingCall")
public final class HeirOngoingCallPlugin extends Plugin {
    private final Runnable changed = () -> notifyListeners("ongoingCall", snapshot());

    @Override public void load() {
        super.load();
        HeirInCallService.observe(changed);
    }

    @Override protected void handleOnDestroy() {
        HeirInCallService.unobserve(changed);
        super.handleOnDestroy();
    }

    /** The live calls, oldest first: {@code {calls: [{id, state, connectedAt}]}}. */
    static JSObject snapshot() {
        JSArray calls = new JSArray();
        for (String id : HeirInCallService.callIds()) {
            Call call = HeirInCallService.call(id);
            if (call == null) continue;
            // One reading of the state for both fields, so a call never reports a clock it has not earned.
            int telecom = call.getState();
            String state = HeirCallPresentation.ongoingState(telecom);
            if (state == null) continue;
            Call.Details details = call.getDetails();
            Long connected = HeirCallPresentation.ongoingConnectedAt(telecom, details == null ? 0 : details.getConnectTimeMillis());
            JSObject row = new JSObject();
            row.put("id", id);
            row.put("state", state);
            row.put("connectedAt", connected != null ? (Object) connected : JSObject.NULL);
            calls.put(row);
        }
        JSObject out = new JSObject();
        out.put("calls", calls);
        return out;
    }

    @PluginMethod public void ongoingCall(PluginCall call) { call.resolve(snapshot()); }

    /** Opens the call screen on the call, as its notice does. */
    @PluginMethod public void showCall(PluginCall call) {
        String id = call.getString("id");
        boolean known = id != null && HeirInCallService.call(id) != null;
        if (known) {
            getContext().startActivity(new Intent(getContext(), HeirCallActivity.class).putExtra("callId", id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        }
        JSObject out = new JSObject();
        out.put("shown", known);
        call.resolve(out);
    }

    /**
     * Declines a ringing call (including one Telecom simulates as ringing, which the bar labels
     * ringing with Decline) and disconnects any other, as the call screen's Decline and End do.
     */
    @PluginMethod public void endCall(PluginCall call) {
        JSObject out = new JSObject();
        out.put("ended", end(call.getString("id")));
        call.resolve(out);
    }

    static boolean end(String id) {
        Call current = id == null ? null : HeirInCallService.call(id);
        if (current == null) return false;
        return HeirCallPresentation.ringing(current.getState())
            ? HeirInCallService.rejectCall(id, false, null)
            : HeirInCallService.disconnectCall(id);
    }
}
