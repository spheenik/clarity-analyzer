package skadistats.clarity.analyzer.replay;

import javafx.collections.FXCollections;
import org.testng.SkipException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static org.testng.Assert.assertEquals;

final class TickLogTestSupport {

    private static final int CHUNKS = 7;
    private static final int TEXT_ON_CHUNK = 3;
    private static final int TEXT_OFF_CHUNK = 5;

    private TickLogTestSupport() {
    }

    static Path replay(String name) {
        var replay = Path.of(System.getProperty("clarity.replays", "replays"), name);
        if (!Files.isRegularFile(replay)) {
            throw new SkipException("replay not available: " + replay);
        }
        return replay;
    }

    static void assertFilterMatchesLinear(TickLogIndex.Kind kind, List<? extends TickLogRow> rows) {
        var source = FXCollections.<TickLogRow>observableArrayList();
        var filter = new TickLogFilter(kind, source);
        var overrides = new HashMap<String, Boolean>();
        var text = "";
        var chunk = Math.max(1, rows.size() / CHUNKS);
        var chunkNo = 0;
        for (var from = 0; from < rows.size(); from += chunk) {
            source.addAll(rows.subList(from, Math.min(rows.size(), from + chunk)));
            chunkNo++;
            if (chunkNo == TEXT_ON_CHUNK) {
                text = probeText(source);
                filter.setText(text);
            } else if (chunkNo == TEXT_OFF_CHUNK) {
                text = "";
                filter.setText(" ");
            }
            assertFilterState(kind, filter, source, overrides, text);
        }
        for (var category : List.copyOf(filter.getCategories())) {
            var toggled = !filter.isSelected(category);
            filter.setSelected(category, toggled);
            overrides.put(category, toggled);
            assertFilterState(kind, filter, source, overrides, text);
        }
        for (var category : List.copyOf(filter.getCategories())) {
            filter.setSelected(category, true);
            overrides.put(category, true);
        }
        text = probeText(source);
        filter.setText(text.toUpperCase());
        assertFilterState(kind, filter, source, overrides, text);
    }

    private static String probeText(List<? extends TickLogRow> rows) {
        for (var i = rows.size() / 2; i < rows.size(); i++) {
            var row = rows.get(i);
            for (var token : row.text().toLowerCase().split("[^a-z0-9_]+")) {
                if (token.length() >= 3 && row.matches(token)) return token;
            }
        }
        return "";
    }

    private static void assertFilterState(TickLogIndex.Kind kind, TickLogFilter filter, List<TickLogRow> source,
                                          Map<String, Boolean> overrides, String text) {
        var seen = new TreeSet<>(kind.categoryOrderOrNatural());
        source.forEach(r -> seen.add(r.category()));
        assertEquals(List.copyOf(filter.getCategories()), List.copyOf(seen));

        var expected = source.stream()
                .filter(r -> overrides.getOrDefault(r.category(), kind.selectedByDefault().test(r.category())))
                .filter(r -> text.isEmpty() || r.matches(text))
                .toList();
        assertEquals(List.copyOf(filter.getFiltered()), expected);

        var last = source.isEmpty() ? 0 : source.get(source.size() - 1).tick();
        var ticks = new ArrayList<>(List.of(-1, 0, 1, last - 1, last, last + 1, last + 1000));
        for (var i = 1; i < 20; i++) {
            ticks.add((int) ((long) last * i / 20));
        }
        for (var i = 0; i < expected.size(); i += Math.max(1, expected.size() / 10)) {
            var t = expected.get(i).tick();
            ticks.add(t - 1);
            ticks.add(t);
        }
        for (var tick : ticks) {
            var count = 0;
            while (count < expected.size() && expected.get(count).tick() <= tick) {
                count++;
            }
            assertEquals(filter.boundary(tick), count, "tick " + tick);
        }
    }

}
