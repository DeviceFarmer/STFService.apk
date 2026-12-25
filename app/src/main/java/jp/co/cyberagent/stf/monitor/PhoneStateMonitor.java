package jp.co.cyberagent.stf.monitor;

import android.content.Context;
import android.telephony.PhoneStateListener;
import android.telephony.ServiceState;
import android.telephony.TelephonyManager;
import android.text.TextUtils;
import android.util.Log;

import jp.co.cyberagent.stf.io.MessageWritable;
import jp.co.cyberagent.stf.proto.Wire;

public class PhoneStateMonitor extends AbstractMonitor {
    private static final String TAG = "STFPhoneStateMonitor";

    // The listener gets its calls on the thread that creates it, and that thread needs a Looper.
    // Monitors are created on the main thread but run on one without a Looper.
    private final PhoneStateListener listener = new PhoneStateListener() {
        @Override
        public void onServiceStateChanged(ServiceState newState) {
            update(newState);
        }
    };

    private final TelephonyManager tm;
    private Wire.PhoneStateEvent lastEvent = null;

    public PhoneStateMonitor(Context context, MessageWritable writer) {
        super(context, writer);
        tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
    }

    @Override
    public void run() {
        Log.i(TAG, "Monitor starting");

        if (tm == null) {
            Log.i(TAG, "No telephony on this device");
            return;
        }

        tm.listen(listener, PhoneStateListener.LISTEN_SERVICE_STATE);

        try {
            synchronized (this) {
                while (!isInterrupted()) {
                    wait();
                }
            }
        }
        catch (InterruptedException e) {
            // Okay
        }
        catch (Exception e) {
            e.printStackTrace();
        }
        finally {
            Log.i(TAG, "Monitor stopping");

            tm.listen(listener, PhoneStateListener.LISTEN_NONE);
        }
    }

    @Override
    synchronized public void peek(MessageWritable writer) {
        if (lastEvent != null) {
            report(writer, lastEvent);
        }
    }

    synchronized private void update(ServiceState state) {
        Wire.PhoneStateEvent.Builder message = Wire.PhoneStateEvent.newBuilder()
                .setState(stateLabel(state.getState()))
                .setManual(state.getIsManualSelection());

        String operator = getOperator(state);
        if (!TextUtils.isEmpty(operator)) {
            message.setOperator(operator);
        }

        Wire.PhoneStateEvent event = message.build();

        // Android also calls for changes that are not part of the event, such as another cell
        if (!event.equals(lastEvent)) {
            lastEvent = event;
            report(writer, event);
        }
    }

    private void report(MessageWritable writer, Wire.PhoneStateEvent event) {
        Log.i(TAG, String.format("Phone state is %s; %s; %s",
                event.getState(),
                event.getManual() ? "manual" : "automatic",
                event.hasOperator() ? "operator " + event.getOperator() : "no operator"
        ));

        writer.write(Wire.Envelope.newBuilder()
                .setType(Wire.MessageType.EVENT_PHONE_STATE)
                .setMessage(event.toByteString())
                .build());
    }

    private String getOperator(ServiceState state) {
        String operator = null;
        try {
            operator = state.getOperatorAlphaLong();
        }
        catch (SecurityException e) {
            // Same as no operator
        }

        // Since Android 10 the state only names the operator to apps with access to the location.
        // The telephony manager gives the same name and needs no permission.
        return TextUtils.isEmpty(operator) ? tm.getNetworkOperatorName() : operator;
    }

    private String stateLabel(int state) {
        switch (state) {
            case ServiceState.STATE_EMERGENCY_ONLY:
                return "emergency_only";
            case ServiceState.STATE_IN_SERVICE:
                return "in_service";
            case ServiceState.STATE_OUT_OF_SERVICE:
                return "out_of_service";
            case ServiceState.STATE_POWER_OFF:
                return "power_off";
            default:
                return "unknown_" + state;
        }
    }
}
