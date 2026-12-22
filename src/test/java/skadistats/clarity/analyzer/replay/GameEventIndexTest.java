package skadistats.clarity.analyzer.replay;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import skadistats.clarity.event.Insert;
import skadistats.clarity.model.GameEvent;
import skadistats.clarity.model.GameEventDescriptor;
import skadistats.clarity.processor.gameevents.OnGameEvent;
import skadistats.clarity.processor.runner.Context;
import skadistats.clarity.processor.runner.SimpleRunner;
import skadistats.clarity.source.MappedFileSource;

import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class GameEventIndexTest {

    public static class Linear {
        @Insert
        Context context;
        final List<GameEventRow> all = new ArrayList<>();

        @OnGameEvent
        public void onEvent(GameEvent e) {
            all.add(GameEventRow.of(context.getTick(), e));
        }
    }

    @DataProvider(name = "replays")
    public Object[][] replays() {
        return new Object[][]{
                {"dota/s2/normal/1855773320.dem"},
                {"dota/s1/normal/271076032.dem"},
                {"deadlock/351/74696322.dem"},
                {"cs2/350/3dmax-vs-falcons-m1-anubis.dem"},
                {"csgo/s1/hellraisers-vs-north-overpass.dem"},
        };
    }

    @Test(dataProvider = "replays")
    public void indexEqualsLinearPass(String name) throws Exception {
        var path = TickLogTestSupport.replay(name).toString();

        var raw = new Linear();
        try (var source = new MappedFileSource(path)) {
            new SimpleRunner(source).runWith(raw);
        }
        var skipped = raw.all.stream().filter(r -> r.category().equals("dota_combatlog")).count();
        var linear = raw.all.stream().filter(r -> !r.category().equals("dota_combatlog")).toList();

        var index = GameEventIndex.create(Runnable::run);
        var t0 = System.nanoTime();
        try (var source = new MappedFileSource(path)) {
            index.run(source);
        }
        var millis = (System.nanoTime() - t0) / 1_000_000;
        System.out.printf("%s: %d events, %d ms%n", name, index.getRows().size(), millis);

        assertTrue(linear.size() > 100, "expected game events");
        assertEquals(index.getRows().size(), linear.size());
        assertEquals(List.copyOf(index.getRows()), linear);
        for (var i = 1; i < linear.size(); i++) {
            assertTrue(linear.get(i - 1).tick() <= linear.get(i).tick(), "tick order at " + i);
        }
        if (name.startsWith("dota/s1/")) {
            assertTrue(skipped > 0, "replay has no dota_combatlog events to skip");
        }
        assertEquals(index.getRows().size(), raw.all.size() - skipped);
        assertTrue(index.getRows().stream().noneMatch(r -> r.category().equals("dota_combatlog")));

        TickLogTestSupport.assertFilterMatchesLinear(GameEventIndex.KIND, List.copyOf(index.getRows()));
    }

}
