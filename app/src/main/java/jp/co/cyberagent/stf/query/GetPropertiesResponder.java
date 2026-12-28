package jp.co.cyberagent.stf.query;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build;
import android.telephony.TelephonyManager;
import android.text.TextUtils;
import android.util.Log;

import com.google.protobuf.GeneratedMessageLite;
import com.google.protobuf.InvalidProtocolBufferException;

import java.util.ArrayList;

import jp.co.cyberagent.stf.proto.Wire;
import jp.co.cyberagent.stf.util.NetworkUtil;

public class GetPropertiesResponder extends AbstractResponder {
    private static final String TAG = GetPropertiesResponder.class.getSimpleName();

    public GetPropertiesResponder(Context context) {
        super(context);
    }

    @SuppressLint("MissingPermission") //fall back to nulls on newer Android versions
    @Override
    public GeneratedMessageLite respond(Wire.Envelope envelope) throws InvalidProtocolBufferException {
        Wire.GetPropertiesRequest request =
                Wire.GetPropertiesRequest.parseFrom(envelope.getMessage());

        ArrayList<Wire.Property> properties = new ArrayList<Wire.Property>();
        TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);

        for (String name : request.getPropertiesList()) {
            if (tm == null) {
                Log.d(TAG, "No telephony on this device, so none of the properties");
                break;
            }

            String value = null;
            try {
                switch (name) {
                    case "imei":
                        value = getValueOrNull(tm::getDeviceId);
                        break;
                    case "imsi":
                        value = getValueOrNull(tm::getSubscriberId);
                        break;
                    case "phoneNumber":
                        value = tm.getLine1Number();
                        break;
                    case "iccid":
                        value = getValueOrNull(tm::getSimSerialNumber);
                        break;
                    case "operator":
                        if (tm.getPhoneType() == TelephonyManager.PHONE_TYPE_CDMA) {
                            value = tm.getSimOperatorName();
                        } else {
                            value = tm.getNetworkOperatorName();
                            if (TextUtils.isEmpty(value)) {
                                value = tm.getSimOperatorName();
                            }
                        }
                        break;
                    case "network":
                        // Of the SIM used for data. Since Android 13 a permission that is granted
                        // on install is enough for the newer method, but not for the older one.
                        value = NetworkUtil.getNetworkType(
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                        ? tm.getDataNetworkType() : tm.getNetworkType());
                        break;
                    default:
                        Log.d(TAG, "unknown property request");

                }
                if (!TextUtils.isEmpty(value)) {
                    properties.add(Wire.Property.newBuilder()
                            .setName(name)
                            .setValue(value)
                            .build());
                }
            } catch (SecurityException e) {
                Log.d(TAG, "Security exception trying to retrieve " + name);
            } catch (UnsupportedOperationException e) {
                // Since Android 15 on a device without telephony
                Log.d(TAG, "The device does not support " + name);
            }
        }

        return Wire.Envelope.newBuilder()
                .setId(envelope.getId())
                .setType(Wire.MessageType.GET_PROPERTIES)
                .setMessage(Wire.GetPropertiesResponse.newBuilder()
                        .setSuccess(true)
                        .addAllProperties(properties)
                        .build()
                        .toByteString())
                .build();
    }

    private static String getValueOrNull(StringCallable callable) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return null;
        }
        return callable.call();
    }

    @Override
    public void cleanup() {
        // No-op
    }
}
