package jp.co.cyberagent.stf.query;

import android.content.ClipData;
import android.content.Context;
import android.util.Log;

import com.google.protobuf.GeneratedMessageLite;
import com.google.protobuf.InvalidProtocolBufferException;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import jp.co.cyberagent.stf.Service;
import jp.co.cyberagent.stf.proto.Wire;

public class GetClipboardResponder extends AbstractResponder {
    private static final String TAG = GetClipboardResponder.class.getSimpleName();

    public GetClipboardResponder(Context context) {
        super(context);
    }

    @Override
    public GeneratedMessageLite respond(Wire.Envelope envelope) throws InvalidProtocolBufferException {
        Wire.GetClipboardRequest request =
                Wire.GetClipboardRequest.parseFrom(envelope.getMessage());

        switch (request.getType()) {
            case TEXT:
                CharSequence text;

                try {
                    // A link to the content of another app is read from that app, and there is no
                    // way to end that. The thread stays until the app answers or ends.
                    FutureTask<CharSequence> task = new FutureTask<>(this::getClipboardText);
                    new Thread(task, "Clipboard").start();
                    text = task.get(APP_TIMEOUT_MS, TimeUnit.MILLISECONDS);
                } catch (ExecutionException | TimeoutException e) {
                    Log.w(TAG, "Unable to read the clipboard", e);
                    return failure(envelope);
                } catch (InterruptedException e) {
                    // The connection is ending
                    Thread.currentThread().interrupt();
                    return failure(envelope);
                }

                if (text == null) {
                    return Wire.Envelope.newBuilder()
                        .setId(envelope.getId())
                        .setType(Wire.MessageType.GET_CLIPBOARD)
                        .setMessage(Wire.GetClipboardResponse.newBuilder()
                                .setSuccess(true)
                                .setType(Wire.ClipboardType.TEXT)
                                .build()
                                .toByteString())
                        .build();
                }

                return Wire.Envelope.newBuilder()
                        .setId(envelope.getId())
                        .setType(Wire.MessageType.GET_CLIPBOARD)
                        .setMessage(Wire.GetClipboardResponse.newBuilder()
                                .setSuccess(true)
                                .setType(Wire.ClipboardType.TEXT)
                                .setText(text.toString())
                                .build()
                                .toByteString())
                        .build();
            default:
                return failure(envelope);
        }
    }

    private static GeneratedMessageLite failure(Wire.Envelope envelope) {
        return Wire.Envelope.newBuilder()
                .setId(envelope.getId())
                .setType(Wire.MessageType.GET_CLIPBOARD)
                .setMessage(Wire.GetClipboardResponse.newBuilder()
                    .setSuccess(false)
                    .build()
                    .toByteString())
                .build();
    }

    @Override
    public void cleanup() {
        // No-op
    }

    private CharSequence getClipboardText() {
        android.content.ClipboardManager clipboardManager =
                (android.content.ClipboardManager) Service.getClipboardManager();
        ClipData clipData = clipboardManager.getPrimaryClip();
        if (clipData != null) {
            for (int i = 0; i < clipData.getItemCount(); i++) {
                ClipData.Item clipItem = clipData.getItemAt(i);
                CharSequence clip = clipItem.coerceToText(context.getApplicationContext());
                if (!clip.toString().isEmpty()) {
                    return clip;
                }
            }
        }
        return null;
    }
}
