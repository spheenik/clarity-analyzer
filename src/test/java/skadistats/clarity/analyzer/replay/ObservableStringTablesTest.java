package skadistats.clarity.analyzer.replay;

import org.testng.SkipException;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import skadistats.clarity.event.Insert;
import skadistats.clarity.model.StringTable;
import skadistats.clarity.processor.stringtables.OnStringTableCreated;
import skadistats.clarity.processor.stringtables.StringTables;
import skadistats.clarity.processor.stringtables.UsesStringTable;
import skadistats.clarity.processor.runner.ControllableRunner;
import skadistats.clarity.source.MappedFileSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

/**
 * Drives {@link ObservableStringTables} with a snapshot-seeking runner, executing the FX-side batches on the test
 * thread, and compares the mirrored tables with clarity's {@link StringTables} state.
 */
public class ObservableStringTablesTest {

    private static final double[] SEEK_FRACTIONS = {0.3, 0.6, 0.2, 0.5, 0.1, 0.9, 0.45, 0.45, 0.05, 0.7};
    private static final int FOLLOWING_TICKS = 5;
    private static final int PLAYBACK_TICKS = 120;
    private static final int PLAYBACK_CHECK_INTERVAL = 10;

    @UsesStringTable("*")
    public static class Oracle {
        @Insert
        StringTables stringTables;
        final Set<String> names = new TreeSet<>();

        @OnStringTableCreated
        public void onCreated(int numTables, StringTable table) {
            names.add(table.getName());
        }
    }

    private static Path replay(String name) {
        var replay = Path.of(System.getProperty("clarity.replays", "replays"), name);
        if (!Files.isRegularFile(replay)) {
            throw new SkipException("replay not available: " + replay);
        }
        return replay;
    }

    @DataProvider(name = "replays")
    public Object[][] replays() {
        return new Object[][]{
                {"dota/s2/normal/1855773320.dem"},
                {"deadlock/351/74696322.dem"},
                {"cs2/350/3dmax-vs-falcons-m1-anubis.dem"},
        };
    }

    @Test(dataProvider = "replays")
    public void mirrorEqualsParserStateAcrossSeeks(String name) throws Exception {
        var source = new MappedFileSource(replay(name).toString());
        var runner = new ControllableRunner(source);
        runner.withSnapshotSeek(ReplayController.SNAPSHOT_INTERVAL);
        var fxQueue = new ConcurrentLinkedQueue<Runnable>();
        var uiBatch = new UiBatch(fxQueue::add);
        var tables = new ObservableStringTables(uiBatch);
        var oracle = new Oracle();
        runner.runWith(uiBatch, tables, oracle);
        try {
            var checker = new Checker(fxQueue, tables, oracle, name);
            var entriesChecked = checker.verify("start");
            for (var i = 1; i <= PLAYBACK_TICKS; i++) {
                runner.tick();
                if (i % PLAYBACK_CHECK_INTERVAL == 0) {
                    entriesChecked += checker.verify("playback tick " + i);
                }
            }
            var lastTick = runner.getLastTick();
            for (var fraction : SEEK_FRACTIONS) {
                runner.seek((int) (lastTick * fraction));
                entriesChecked += checker.verify("seek " + fraction);
                for (var i = 0; i < FOLLOWING_TICKS; i++) {
                    runner.tick();
                    entriesChecked += checker.verify("tick after seek " + fraction);
                }
            }
            assertTrue(entriesChecked > 0, "no entries compared");
            assertTrue(checker.shrinks > 0, "no backward seek shrank a table");
        } finally {
            runner.halt();
            runner.join();
            source.close();
        }
    }

    private static class Checker {
        final Queue<Runnable> fxQueue;
        final ObservableStringTables tables;
        final Oracle oracle;
        final String replay;
        final java.util.Map<String, Integer> lastCounts = new java.util.HashMap<>();
        int shrinks;

        Checker(Queue<Runnable> fxQueue, ObservableStringTables tables, Oracle oracle, String replay) {
            this.fxQueue = fxQueue;
            this.tables = tables;
            this.oracle = oracle;
            this.replay = replay;
        }

        int verify(String where) {
            Runnable batch;
            while ((batch = fxQueue.poll()) != null) {
                batch.run();
            }
            var context = replay + " @ " + where;
            var compared = 0;
            for (var name : oracle.names) {
                var expected = oracle.stringTables.forName(name);
                var actual = tables.getTables().stream().filter(t -> t.getName().equals(name)).findFirst().orElse(null);
                if (expected == null) {
                    assertTrue(actual == null || actual.getEntryCount() == 0, context + ": table " + name + " is gone in the parser");
                    continue;
                }
                assertTrue(actual != null, context + ": table " + name + " missing");
                assertEquals(actual.getEntryCount(), expected.getEntryCount(), context + ": " + name + " entry count");
                assertEquals(actual.getEntries().size(), expected.getEntryCount(), context + ": " + name + " row count");
                var previous = lastCounts.put(name, expected.getEntryCount());
                if (previous != null && previous > expected.getEntryCount()) {
                    shrinks++;
                }
                for (var i = 0; i < expected.getEntryCount(); i++) {
                    var row = actual.getEntries().get(i);
                    assertEquals(row.getIndex(), i, context + ": " + name + " index");
                    assertEquals(row.getKey(), expected.getNameByIndex(i), context + ": " + name + "[" + i + "] key");
                    assertTrue(Objects.equals(row.getValue(), expected.getValueByIndex(i)), context + ": " + name + "[" + i + "] value");
                    compared++;
                }
            }
            assertEquals(tables.getTables().size(), tables.getTables().stream().map(ObservableStringTables.Table::getName).distinct().count(), context + ": duplicate tables");
            return compared;
        }
    }

}
