package jp.co.cyberagent.stf.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.google.protobuf.ByteString;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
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
        final RuntimeException error = new IllegalStateException();
        Failures failures = new Failures();
        MessageWriter writer = new MessageWriter(new OutputStream() {
            @Override
            public void write(int b) {
                throw error;
            }
        }, failures);

        writer.write(message());
        assertSame(error, failures.reported.poll(5, TimeUnit.SECONDS));
    }

    /**
     * A client that does not read until it is told to, or until the connection is closed.
     */
    private static class StalledOutput extends ByteArrayOutputStream {
        private final CountDownLatch end = new CountDownLatch(1);
        private volatile boolean closed = false;

        void resume() {
            end.countDown();
        }

        @Override
        public void close() {
            closed = true;
            end.countDown();
        }

        @Override
        public void write(byte[] b, int off, int len) {
            try {
                end.await();
            }
            catch (InterruptedException e) {
                // Does not end a write to a socket either
                write(b, off, len);
                return;
            }
            if (closed) {
                throw new IllegalStateException("closed");
            }
            super.write(b, off, len);
        }
    }

    private static Wire.Envelope message(int id, int size) {
        return Wire.Envelope.newBuilder()
                .setId(id)
                .setType(Wire.MessageType.GET_CLIPBOARD)
                .setMessage(ByteString.copyFrom(new byte[size]))
                .build();
    }

    @Test
    public void failsOnceWhenTooManyMessagesWait() throws InterruptedException {
        StalledOutput out = new StalledOutput();
        Failures failures = new Failures();
        MessageWriter writer = new MessageWriter(out, failures);

        for (int i = 0; i < MessageWriter.MAX_PENDING_MESSAGES; ++i) {
            writer.write(message());
        }
        assertNull(failures.reported.poll());

        writer.write(message());
        assertTrue(failures.reported.poll() instanceof IOException);

        writer.write(message());
        out.close();
        assertNull(failures.reported.poll(200, TimeUnit.MILLISECONDS));
    }

    @Test
    public void failsWhenTooManyBytesWait() {
        Failures failures = new Failures();
        MessageWriter writer = new MessageWriter(new StalledOutput(), failures);

        writer.write(message(1, (int) MessageWriter.MAX_PENDING_BYTES));
        assertNull(failures.reported.poll());

        writer.write(message(2, 1));
        assertTrue(failures.reported.poll() instanceof IOException);
    }

    @Test
    public void writesEverythingInOrderToAClientThatReadsLate() throws Exception {
        StalledOutput out = new StalledOutput();
        Failures failures = new Failures();
        MessageWriter writer = new MessageWriter(out, failures);
        int id = 0;

        // More than the limits in total, but never at once
        for (int round = 0; round < 3; ++round) {
            for (int i = 0; i < MessageWriter.MAX_PENDING_MESSAGES / 2; ++i) {
                writer.write(message(++id, 1000));
            }
            out.resume();
            int expected = 0;
            for (int i = 1; i <= id; ++i) {
                expected += message(i, 1000).getSerializedSize() + 2;
            }
            for (int i = 0; i < 5000 && out.size() < expected; ++i) {
                Thread.sleep(1);
            }
        }

        assertNull(failures.reported.poll());
        ByteArrayInputStream in = new ByteArrayInputStream(out.toByteArray());
        for (int i = 1; i <= id; ++i) {
            assertEquals(i, Wire.Envelope.parseDelimitedFrom(in).getId());
        }
        assertEquals(0, in.available());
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
