package skadistats.clarity.analyzer.replay;

import org.testng.annotations.Test;
import skadistats.clarity.source.MappedFileSource;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class TickLogIndexLiveTest {

    private static final String REPLAY = "dota/s2/normal/1855773320.dem";
    private static final String THREAD_NAME = "tick-log-index-" + GameEventIndex.KIND.title();

    private static boolean indexThreadAlive() {
        return Thread.getAllStackTraces().keySet().stream().anyMatch(t -> t.getName().equals(THREAD_NAME) && t.isAlive());
    }

    private static boolean await(BooleanSupplier condition, long timeoutMillis) throws InterruptedException {
        var deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) return false;
            Thread.sleep(10);
        }
        return true;
    }

    private static void drain(ConcurrentLinkedQueue<Runnable> queue) {
        Runnable r;
        while ((r = queue.poll()) != null) {
            r.run();
        }
    }

    @Test
    public void startRunsToCompletionAndThreadEnds() throws Exception {
        var path = TickLogTestSupport.replay(REPLAY);
        var queue = new ConcurrentLinkedQueue<Runnable>();
        var index = GameEventIndex.create(queue::add);

        index.start(path.toFile(), 1, TimeUnit.SECONDS);
        assertTrue(await(() -> !indexThreadAlive(), 120_000), "index thread did not end");
        drain(queue);
        var rows = List.copyOf(index.getRows());
        assertTrue(rows.size() > 100, "expected game events");

        var reference = GameEventIndex.create(Runnable::run);
        try (var source = new MappedFileSource(path.toString())) {
            reference.run(source);
        }
        assertEquals(rows, List.copyOf(reference.getRows()));

        index.stop();
    }

    @Test
    public void stopWhileRunningAbortsPromptly() throws Exception {
        var path = TickLogTestSupport.replay(REPLAY);
        var queue = new ConcurrentLinkedQueue<Runnable>();
        var index = GameEventIndex.create(queue::add);

        index.start(path.toFile(), 120, TimeUnit.SECONDS);
        assertTrue(await(() -> !queue.isEmpty(), 60_000), "no rows arrived");
        assertTrue(indexThreadAlive());

        var t0 = System.nanoTime();
        index.stop();
        assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0) < 2_000, "stop() blocked");
        assertTrue(await(() -> !indexThreadAlive(), 10_000), "index thread still running after stop()");
        drain(queue);
        assertFalse(index.getRows().isEmpty());
    }

}
