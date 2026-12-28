package jp.co.cyberagent.stf.monitor;

import android.content.Context;
import android.os.Build;
import android.telephony.AccessNetworkConstants;
import android.telephony.NetworkRegistrationInfo;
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
    private int lastNetworkType = 0;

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

        int networkType = getNetworkType(state);

        // Android also calls for changes that are not part of the event, such as another cell. The
        // network type is not part of it either, but clients read it again when they get an event.
        if (!event.equals(lastEvent) || networkType != lastNetworkType) {
            lastEvent = event;
            lastNetworkType = networkType;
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

    /**
     * Only good for noticing a change, as the numbers differ between Android versions. The type in
     * TelephonyManager needs a permission since Android 7, but the state has it for everyone.
     */
    private int getNetworkType(ServiceState state) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            for (NetworkRegistrationInfo info : state.getNetworkRegistrationInfoList()) {
                if (info.getTransportType() == AccessNetworkConstants.TRANSPORT_TYPE_WWAN
                        && (info.getDomain() & NetworkRegistrationInfo.DOMAIN_PS) != 0) {
                    return info.getAccessNetworkTechnology();
                }
            }
            return 0;
        }

        try {
            // Hidden, and closed to this app since Android 12
            int type = (Integer) ServiceState.class.getMethod("getRilDataRadioTechnology").invoke(state);
            // LTE with carrier aggregation (19) comes and goes, and is reported as LTE (14) elsewhere
            return type == 19 ? 14 : type;
        }
        catch (Exception e) {
            // Android 4.2 and older do not have it
            return 0;
        }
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
