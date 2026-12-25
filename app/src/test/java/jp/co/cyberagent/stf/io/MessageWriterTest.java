package jp.co.cyberagent.stf.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.google.protobuf.ByteString;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import jp.co.cyberagent.stf.proto.Wire;

public class MessageWriterTest {
    private static Wire.Envelope message() {
        return Wire.Envelope.newBuilder()
                .setType(Wire.MessageType.EVENT_BATTERY)
                .setMessage(ByteString.EMPTY)
                .build();
    }

    private static class Failures implements MessageWriter.FailureListener {
        final BlockingQueue<Throwable> reported = new LinkedBlockingQueue<>();

        @Override
        public void onWriteFailure(Throwable e) {
            reported.add(e);
        }
    }

    @Test
    public void reportsAFailedWriteOnceAndIgnoresLaterOnes() throws InterruptedException {
        final IOException error = new IOException("closed");
        Failures failures = new Failures();
        MessageWriter writer = new MessageWriter(new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw error;
            }
        }, failures);

        writer.write(message());
        assertSame(error, failures.reported.poll(5, TimeUnit.SECONDS));

        // Used to throw RejectedExecutionException into the broadcasting monitor
        writer.write(message());
        assertNull(failures.reported.poll(200, TimeUnit.MILLISECONDS));
    }

    @Test
    public void reportsAnUncheckedException() throws InterruptedException {
        Failures failures = new Failures();
        MessageWriter writer = new MessageWriter(new ByteArrayOutputStream(), failures);

        writer.write(null);
        assertTrue(failures.reported.poll(5, TimeUnit.SECONDS) instanceof NullPointerException);
    }

    @Test
    public void broadcastsWhileClientsComeAndGo() throws InterruptedException {
        final MessageWriter.Pool pool = new MessageWriter.Pool();
        final AtomicReference<Throwable> error = new AtomicReference<>();
        final long until = System.currentTimeMillis() + 1000;

        final MessageWriter[] writers = new MessageWriter[8];
        for (int i = 0; i < writers.length; ++i) {
            writers[i] = new MessageWriter(new ByteArrayOutputStream(), new Failures());
            pool.add(writers[i]);
        }

        Thread clients = new Thread(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; System.currentTimeMillis() < until; ++i) {
                    MessageWriter writer = writers[i % writers.length];
                    pool.remove(writer);
                    pool.add(writer);
                }
            }
        });
        Thread broadcaster = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    while (System.currentTimeMillis() < until) {
                        pool.write(message());
                    }
                }
                catch (Throwable e) {
                    error.set(e);
                }
            }
        });

        clients.start();
        broadcaster.start();
        clients.join();
        broadcaster.join();
        assertEquals(null, error.get());
    }
}
