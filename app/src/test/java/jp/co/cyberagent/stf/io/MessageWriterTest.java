package jp.co.cyberagent.stf.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.protobuf.ByteString;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.concurrent.CountDownLatch;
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

    @Test
    public void ignoresWritesAfterTheSocketWentAway() throws InterruptedException {
        final CountDownLatch failed = new CountDownLatch(1);
        MessageWriter writer = new MessageWriter(new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                failed.countDown();
                throw new IOException("closed");
            }
        });

        writer.write(message());
        assertTrue(failed.await(5, TimeUnit.SECONDS));
        // Let the failed write shut the executor down
        Thread.sleep(200);

        // Used to throw RejectedExecutionException into the broadcasting monitor
        writer.write(message());
    }

    @Test
    public void broadcastsWhileClientsComeAndGo() throws InterruptedException {
        final MessageWriter.Pool pool = new MessageWriter.Pool();
        final AtomicReference<Throwable> error = new AtomicReference<>();
        final long until = System.currentTimeMillis() + 1000;

        final MessageWriter[] writers = new MessageWriter[8];
        for (int i = 0; i < writers.length; ++i) {
            writers[i] = new MessageWriter(new ByteArrayOutputStream());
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
