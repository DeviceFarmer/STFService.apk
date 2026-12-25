package jp.co.cyberagent.stf.io;

import android.util.Log;

import com.google.protobuf.GeneratedMessageLite;
import com.google.protobuf.InvalidProtocolBufferException;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import jp.co.cyberagent.stf.proto.Wire;
import jp.co.cyberagent.stf.query.AbstractResponder;

public class MessageRouter {
    private static final String TAG = "STFMessageRouter";
    private static final long SLOW_REQUEST_MS = 2000;

    // Reports requests that are still not handled, for all connections
    private static final ScheduledExecutorService slowRequestTimer =
            Executors.newSingleThreadScheduledExecutor();

    private Map<Wire.MessageType, AbstractResponder> responders = new HashMap<Wire.MessageType, AbstractResponder>();
    private MessageWriter writer;

    public MessageRouter(MessageWriter writer) {
        this.writer = writer;
    }

    public void register(Wire.MessageType type, AbstractResponder responder) {
        responders.put(type, responder);
    }

    public boolean route(Wire.Envelope envelope) throws InvalidProtocolBufferException {
        AbstractResponder responder = responders.get(envelope.getType());

        if (responder != null) {
            writer.write(respond(responder, envelope));
            return true;
        }

        return false;
    }

    private GeneratedMessageLite respond(AbstractResponder responder, Wire.Envelope envelope) throws InvalidProtocolBufferException {
        final Wire.MessageType type = envelope.getType();
        final Thread thread = Thread.currentThread();

        ScheduledFuture<?> stuckWarning = slowRequestTimer.schedule(new Runnable() {
            @Override
            public void run() {
                Throwable position = new Throwable("Current position");
                position.setStackTrace(thread.getStackTrace());
                Log.w(TAG, String.format("%s is still not handled after %d ms", type, SLOW_REQUEST_MS), position);
            }
        }, SLOW_REQUEST_MS, TimeUnit.MILLISECONDS);

        long start = System.nanoTime();

        try {
            return responder.respond(envelope);
        }
        finally {
            stuckWarning.cancel(false);

            long duration = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            if (duration >= SLOW_REQUEST_MS) {
                Log.w(TAG, String.format("%s took %d ms", type, duration));
            }
        }
    }

    public void cleanup() {
        for (AbstractResponder responder : responders.values()) {
            try {
                responder.cleanup();
            }
            catch (Throwable e) {
                // Must not keep the others from cleaning up, or the connection from being closed
                Log.e(TAG, "Cleanup of " + responder.getClass().getSimpleName() + " failed", e);
            }
        }
    }
}
