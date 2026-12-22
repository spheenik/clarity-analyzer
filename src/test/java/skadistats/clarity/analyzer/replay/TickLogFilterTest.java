package skadistats.clarity.analyzer.replay;

import javafx.collections.FXCollections;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class TickLogFilterTest {

    record Row(int tick, String category, String text) implements TickLogRow {
        @Override
        public String time() {
            return String.valueOf(tick);
        }

        @Override
        public boolean matches(String lowerCaseText) {
            return text.toLowerCase().contains(lowerCaseText);
        }
    }

    private static final TickLogIndex.Kind KIND = new TickLogIndex.Kind(
            "test", "", "tick", "category", c -> !c.startsWith("quiet"), null);

    private static List<TickLogRow> rows() {
        var rows = new ArrayList<TickLogRow>();
        var categories = List.of("alpha", "beta", "quiet", "gamma", "alpha", "quiet2", "beta");
        for (var i = 0; i < 400; i++) {
            var category = categories.get(i % 5 == 0 ? (i / 5) % categories.size() : (i * 3) % 4);
            rows.add(new Row(i / 3, category, "entry " + i + (i % 7 == 0 ? " Needle" : "")));
        }
        return rows;
    }

    @Test
    public void matchesLinearComputationWhileRowsArriveIncrementally() {
        TickLogTestSupport.assertFilterMatchesLinear(KIND, rows());
    }

    @Test
    public void categoryAppearingAfterFilterWasSetFollowsItsDefault() {
        var source = FXCollections.<TickLogRow>observableArrayList();
        var filter = new TickLogFilter(KIND, source);
        filter.setText("");
        source.add(new Row(1, "alpha", "a"));
        assertEquals(filter.getFiltered().size(), 1);

        source.add(new Row(2, "late", "b"));
        source.add(new Row(3, "quiet-late", "c"));
        assertEquals(filter.getFiltered().stream().map(TickLogRow::category).toList(), List.of("alpha", "late"));
        assertEquals(List.copyOf(filter.getCategories()), List.of("alpha", "late", "quiet-late"));
        assertTrue(filter.isSelected("late"));
        assertFalse(filter.isSelected("quiet-late"));

        filter.setSelected("quiet-late", true);
        assertEquals(filter.getFiltered().size(), 3);
        assertEquals(filter.boundary(2), 2);
    }

    @Test
    public void rowsPresentAtConstructionAreScanned() {
        var source = FXCollections.<TickLogRow>observableArrayList(rows());
        var filter = new TickLogFilter(KIND, source);
        assertEquals(List.copyOf(filter.getCategories()), List.of("alpha", "beta", "gamma", "quiet", "quiet2"));
        assertFalse(filter.getFiltered().isEmpty());
        assertTrue(filter.getFiltered().stream().noneMatch(r -> r.category().startsWith("quiet")));
    }

}
