package jp.co.cyberagent.stf.query;

import android.content.Context;
import android.media.AudioManager;
import android.util.Log;

import com.google.protobuf.GeneratedMessageLite;
import com.google.protobuf.InvalidProtocolBufferException;

import jp.co.cyberagent.stf.proto.Wire;

public class SetRingerModeResponder extends AbstractResponder {
    private static final String TAG = "STFSetRingerMode";

    public SetRingerModeResponder(Context context) {
        super(context);
    }

    @Override
    public GeneratedMessageLite respond(Wire.Envelope envelope) throws InvalidProtocolBufferException {
        Wire.SetRingerModeRequest request =
                Wire.SetRingerModeRequest.parseFrom(envelope.getMessage());

        AudioManager am = (AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
        boolean success = true;

        try {
            switch (request.getMode()) {
                case SILENT:
                    am.setRingerMode(AudioManager.RINGER_MODE_SILENT);
                    break;
                case VIBRATE:
                    am.setRingerMode(AudioManager.RINGER_MODE_VIBRATE);
                    break;
                case NORMAL:
                    am.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
                    break;
            }
        }
        catch (SecurityException e) {
            // Since Android 7 switching to or from silent needs Do Not Disturb access. Thrown
            // out of here, the exception would close the connection without an answer.
            Log.w(TAG, "Unable to set ringer mode", e);
            success = false;
        }

        return Wire.Envelope.newBuilder()
                .setId(envelope.getId())
                .setType(Wire.MessageType.SET_RINGER_MODE)
                .setMessage(Wire.SetRingerModeResponse.newBuilder()
                        .setSuccess(success)
                        .build()
                        .toByteString())
                .build();
    }

    @Override
    public void cleanup() {
        // No-op
    }
}
