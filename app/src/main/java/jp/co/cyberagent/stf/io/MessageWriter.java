package jp.co.cyberagent.stf.io;

import com.google.protobuf.GeneratedMessageLite;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class MessageWriter implements MessageWritable {
    // What may wait for a client that reads slower than we write, or not at all
    static final int MAX_PENDING_MESSAGES = 10000;
    static final long MAX_PENDING_BYTES = 8 * 1024 * 1024;

    private ExecutorService executor = Executors.newSingleThreadExecutor();
    private OutputStream out;
    private FailureListener failureListener;
    private AtomicInteger pendingMessages = new AtomicInteger();
    private AtomicLong pendingBytes = new AtomicLong();
    private AtomicBoolean failed = new AtomicBoolean();

    public static interface Writable {
        public void write(final GeneratedMessageLite message);
    }

    public static interface FailureListener {
        /**
         * Nothing can be written any more. Called once, either on the thread of the writer or on
         * the one that has a message to write, so it must not block.
         */
        public void onWriteFailure(Throwable e);
    }

    public MessageWriter(OutputStream out, FailureListener failureListener) {
        this.out = out;
        this.failureListener = failureListener;
    }

    public void write(final GeneratedMessageLite message) {
        final int size = message.getSerializedSize();
        int messages = pendingMessages.incrementAndGet();
        long bytes = pendingBytes.addAndGet(size);

        // A single message may have any size
        if (messages > MAX_PENDING_MESSAGES || (messages > 1 && bytes > MAX_PENDING_BYTES)) {
            fail(new IOException(String.format("The client does not read, %d messages with %d bytes are waiting", messages, bytes)));
            return;
        }

        try {
            executor.submit(new Runnable() {
                @Override
                public void run() {
                    try {
                        message.writeDelimitedTo(out);
                        // In this order, or write() could count the bytes with another message
                        pendingBytes.addAndGet(-size);
                        pendingMessages.decrementAndGet();
                    }
                    catch (Throwable e) {
                        // Usually the socket went away. Whatever it was, a part of the message may
                        // be written already, so nothing that follows would make sense.
                        fail(e);
                    }
                }
            });
        }
        catch (RejectedExecutionException e) {
            // An earlier write failed and the connection is not cleaned up yet. Thrown on,
            // this would reach the monitor that is broadcasting the message.
        }
    }

    private void fail(Throwable e) {
        // A write that hangs ends with an error too once the connection is closed
        if (failed.compareAndSet(false, true)) {
            executor.shutdownNow();
            failureListener.onWriteFailure(e);
        }
    }

    public static class Pool implements MessageWritable {
        Set<MessageWriter> writers = Collections.synchronizedSet(new HashSet<MessageWriter>());

        public void add(MessageWriter writer) {
            writers.add(writer);
        }

        public void remove(MessageWriter writer) {
            writers.remove(writer);
        }

        public void write(final GeneratedMessageLite message) {
            // Iterating a synchronized set needs its lock, or a client connecting or leaving
            // meanwhile throws ConcurrentModificationException
            synchronized (writers) {
                for (MessageWriter writer : writers) {
                    writer.write(message);
                }
            }
        }
    }
}
