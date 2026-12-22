package skadistats.clarity.analyzer.replay;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import skadistats.clarity.event.Insert;
import skadistats.clarity.model.CombatLogEntry;
import skadistats.clarity.processor.gameevents.OnCombatLogEntry;
import skadistats.clarity.processor.runner.Context;
import skadistats.clarity.processor.runner.SimpleRunner;
import skadistats.clarity.source.MappedFileSource;

import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class CombatLogIndexTest {

    public static class Linear {
        @Insert
        Context context;
        final List<CombatLogRow> rows = new ArrayList<>();

        @OnCombatLogEntry
        public void onEntry(CombatLogEntry cle) {
            rows.add(CombatLogRow.of(context.getTick(), cle));
        }
    }

    @DataProvider(name = "replays")
    public Object[][] replays() {
        return new Object[][]{
                {"dota/s2/normal/1855773320.dem"},
                {"dota/s1/normal/271076032.dem"},
        };
    }

    @Test(dataProvider = "replays")
    public void indexEqualsLinearPass(String name) throws Exception {
        var path = TickLogTestSupport.replay(name).toString();

        var linear = new Linear();
        try (var source = new MappedFileSource(path)) {
            new SimpleRunner(source).runWith(linear);
        }

        var index = CombatLogIndex.create(Runnable::run);
        var runtime = Runtime.getRuntime();
        System.gc();
        var memBefore = runtime.totalMemory() - runtime.freeMemory();
        var t0 = System.nanoTime();
        try (var source = new MappedFileSource(path)) {
            index.run(source);
        }
        var millis = (System.nanoTime() - t0) / 1_000_000;
        System.gc();
        var memAfter = runtime.totalMemory() - runtime.freeMemory();
        System.out.printf("%s: %d entries, %d ms, ~%d KB retained%n", name, index.getRows().size(), millis, (memAfter - memBefore) / 1024);

        assertTrue(linear.rows.size() > 1000, "expected a combat log");
        assertEquals(index.getRows().size(), linear.rows.size());
        assertEquals(List.copyOf(index.getRows()), linear.rows);
        for (var i = 1; i < linear.rows.size(); i++) {
            assertTrue(linear.rows.get(i - 1).tick() <= linear.rows.get(i).tick(), "tick order at " + i);
        }

        TickLogTestSupport.assertFilterMatchesLinear(CombatLogIndex.KIND, List.copyOf(index.getRows()));
    }

}
