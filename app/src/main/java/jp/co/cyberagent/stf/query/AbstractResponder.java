package jp.co.cyberagent.stf.query;

import android.content.Context;

import com.google.protobuf.GeneratedMessageLite;
import com.google.protobuf.InvalidProtocolBufferException;

import jp.co.cyberagent.stf.proto.Wire;

abstract public class AbstractResponder {
    // For a call that depends on another app. The requests of a connection are handled one after
    // another and STF gives up on most of them after 10 seconds, also on those that have to wait.
    static final long APP_TIMEOUT_MS = 8000;

    Context context;

    protected AbstractResponder(Context context) {
        this.context = context;
    }

    abstract public GeneratedMessageLite respond(Wire.Envelope envelope) throws InvalidProtocolBufferException;
    abstract public void cleanup();
}
