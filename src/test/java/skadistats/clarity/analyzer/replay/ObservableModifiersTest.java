package skadistats.clarity.analyzer.replay;

import org.testng.SkipException;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import skadistats.clarity.analyzer.util.TickHelper;
import skadistats.clarity.event.Insert;
import skadistats.clarity.model.EngineId;
import skadistats.clarity.processor.modifiers.Modifier;
import skadistats.clarity.processor.modifiers.Modifiers;
import skadistats.clarity.processor.modifiers.OnModifierAdded;
import skadistats.clarity.processor.modifiers.OnModifierChanged;
import skadistats.clarity.processor.modifiers.OnModifierRemoved;
import skadistats.clarity.processor.modifiers.UsesModifiers;
import skadistats.clarity.processor.runner.Context;
import skadistats.clarity.processor.runner.ControllableRunner;
import skadistats.clarity.processor.runner.OnInit;
import skadistats.clarity.source.MappedFileSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

/**
 * Drives {@link ObservableEntityList} and {@link ObservableModifiers} with a snapshot-seeking runner, executing the
 * FX-side batches on the test thread, and compares the mirrored modifiers with clarity's {@link Modifiers} state.
 */
public class ObservableModifiersTest {

    private static final double[] SEEK_FRACTIONS = {0.3, 0.6, 0.2, 0.5, 0.1, 0.9, 0.45, 0.45, 0.05, 0.7};
    private static final int FOLLOWING_TICKS = 5;

    public static class TickHelperSetup {
        @Insert
        Context context;

        @OnInit
        public void onInit() {
            TickHelper.context = context;
        }
    }

    @UsesModifiers
    public static class Oracle extends TickHelperSetup {
        @Insert
        Modifiers modifiers;
        final Map<Integer, Integer> changeEvents = new HashMap<>();

        @OnModifierAdded
        public void onAdded(Modifier modifier) {
            changeEvents.put(modifier.getSerial(), 0);
        }

        @OnModifierChanged
        public void onChanged(Modifier previous, Modifier current) {
            changeEvents.merge(current.getSerial(), 1, Integer::sum);
        }

        @OnModifierRemoved
        public void onRemoved(Modifier modifier) {
            changeEvents.remove(modifier.getSerial());
        }
    }

    private static Path replay(String name) {
        var replay = Path.of(System.getProperty("clarity.replays", "replays"), name);
        if (!Files.isRegularFile(replay)) {
            throw new SkipException("replay not available: " + replay);
        }
        return replay;
    }

    @DataProvider(name = "modifierReplays")
    public Object[][] modifierReplays() {
        return new Object[][]{
                {"dota/s2/early/1560289528.dem"},
                {"deadlock/351/74696322.dem"},
        };
    }

    @Test(dataProvider = "modifierReplays")
    public void mirrorEqualsParserStateAcrossSeeks(String name) throws Exception {
        var source = new MappedFileSource(replay(name).toString());
        var runner = new ControllableRunner(source);
        runner.withSnapshotSeek(ReplayController.SNAPSHOT_INTERVAL);
        var fxQueue = new ConcurrentLinkedQueue<Runnable>();
        var uiBatch = new UiBatch(fxQueue::add);
        var entityList = new ObservableEntityList(runner.getEngineType(), uiBatch);
        var modifiers = ObservableModifiers.createFor(entityList, uiBatch);
        assertNotNull(modifiers);
        var oracle = new Oracle();
        runner.runWith(uiBatch, entityList, modifiers, oracle);
        try {
            var seenHandles = new HashSet<Integer>();
            var nonEmptyChecks = 0;
            var checker = new Checker(fxQueue, modifiers, oracle, seenHandles, name);
            var lastTick = runner.getLastTick();
            for (var fraction : SEEK_FRACTIONS) {
                runner.seek((int) (lastTick * fraction));
                nonEmptyChecks += checker.verify("seek " + fraction);
                for (var i = 0; i < FOLLOWING_TICKS; i++) {
                    runner.tick();
                    nonEmptyChecks += checker.verify("tick after seek " + fraction);
                }
            }
            assertTrue(nonEmptyChecks > 0, "no checkpoint had active modifiers");
            assertTrue(checker.renewalsSeen > 0, "no renewal without change event observed");
        } finally {
            runner.halt();
            runner.join();
            source.close();
        }
    }

    private static class Checker {
        final Queue<Runnable> fxQueue;
        final ObservableModifiers modifiers;
        final Oracle oracle;
        final Set<Integer> seenHandles;
        final String replay;
        final Map<Integer, Float> lastApplied = new HashMap<>();
        final Map<Integer, Integer> lastChangeCount = new HashMap<>();
        int renewalsSeen;
        int identityMisses;

        Checker(Queue<Runnable> fxQueue, ObservableModifiers modifiers, Oracle oracle, Set<Integer> seenHandles, String replay) {
            this.fxQueue = fxQueue;
            this.modifiers = modifiers;
            this.oracle = oracle;
            this.seenHandles = seenHandles;
            this.replay = replay;
        }

        int verify(String where) {
            Runnable batch;
            while ((batch = fxQueue.poll()) != null) {
                batch.run();
            }
            var context = replay + " @ " + where;
            var expected = oracle.modifiers.getAll().stream().collect(Collectors.toMap(Modifier::getSerial, m -> m));
            var actual = modifiers.getAll().stream().collect(Collectors.toMap(ObservableModifier::getSerial, m -> m));
            assertEquals(actual.keySet(), expected.keySet(), context + ": serials");
            assertEquals(modifiers.getAll().size(), expected.size(), context + ": row count");
                        expected.values().forEach(m -> seenHandles.add(m.getParent()));
            for (var handle : seenHandles) {
                assertEquals(modifiers.countProperty(handle).get(), oracle.modifiers.getByParent(handle).size(), context + ": count of handle " + handle);
            }
            actual.forEach((serial, row) -> assertEquals(row.changeCountProperty().get(), (int) oracle.changeEvents.get(serial), context + ": change count of " + serial));
            expected.forEach((serial, e) -> {
                var row = actual.get(serial);
                assertTrue(row.getModifier() == e, context + ": modifier " + serial + " is stale, lastAppliedTime " + row.getModifier().getLastAppliedTime() + " vs " + e.getLastAppliedTime());
                if (row.getModifier() != e) {
                    identityMisses++;
                }
                var previousTime = lastApplied.get(serial);
                var previousChanges = lastChangeCount.get(serial);
                if (previousTime != null && previousTime != e.getLastAppliedTime() && previousChanges == row.changeCountProperty().get()) {
                    renewalsSeen++;
                }
                lastApplied.put(serial, e.getLastAppliedTime());
                lastChangeCount.put(serial, row.changeCountProperty().get());
            });
            return expected.isEmpty() ? 0 : 1;
        }
    }

    @DataProvider(name = "unsupportedReplays")
    public Object[][] unsupportedReplays() {
        return new Object[][]{
                {"cs2/350/3dmax-vs-falcons-m1-anubis.dem"},
        };
    }

    @Test(dataProvider = "unsupportedReplays")
    public void enginesWithoutModifiersLoadWithoutModifierModel(String name) throws Exception {
        var source = new MappedFileSource(replay(name).toString());
        var runner = new ControllableRunner(source);
        runner.withSnapshotSeek(ReplayController.SNAPSHOT_INTERVAL);
        var fxQueue = new ConcurrentLinkedQueue<Runnable>();
        var uiBatch = new UiBatch(fxQueue::add);
        var entityList = new ObservableEntityList(runner.getEngineType(), uiBatch);
        assertNull(ObservableModifiers.createFor(entityList, uiBatch));
        runner.runWith(uiBatch, entityList, new TickHelperSetup());
        try {
            runner.seek(2000);
            runner.seek(500);
            assertTrue(!fxQueue.isEmpty(), "entity batches expected");
        } finally {
            runner.halt();
            runner.join();
            source.close();
        }
    }

    @Test
    public void supportedEngines() {
        for (var id : EngineId.values()) {
            assertEquals(ObservableModifiers.isSupported(id),
                    id == EngineId.DOTA_S1 || id == EngineId.DOTA_S2 || id == EngineId.DEADLOCK, id.toString());
        }
    }

}
