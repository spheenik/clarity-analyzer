package skadistats.clarity.analyzer.replay;

import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public class TickLogFilter {

    private final TickLogIndex.Kind kind;
    private final Set<String> selected = new HashSet<>();
    private final TreeSet<String> known;
    private final ObservableList<String> categories = FXCollections.observableArrayList();
    private final ObservableList<String> categoriesView = FXCollections.unmodifiableObservableList(categories);
    private final FilteredList<TickLogRow> filtered;
    private String text = "";

    public TickLogFilter(TickLogIndex index) {
        this(index.getKind(), index.getRows());
    }

    public TickLogFilter(TickLogIndex.Kind kind, ObservableList<TickLogRow> rows) {
        this.kind = kind;
        this.known = new TreeSet<>(kind.categoryOrderOrNatural());
        scan(rows);
        rows.addListener((ListChangeListener<TickLogRow>) c -> {
            while (c.next()) {
                if (c.wasAdded()) scan(c.getAddedSubList());
            }
        });
        filtered = new FilteredList<>(rows, this::accepts);
    }

    public ObservableList<TickLogRow> getFiltered() {
        return filtered;
    }

    public ObservableList<String> getCategories() {
        return categoriesView;
    }

    public boolean isSelected(String category) {
        return selected.contains(category);
    }

    public void setSelected(String category, boolean value) {
        if (value ? selected.add(category) : selected.remove(category)) {
            refilter();
        }
    }

    public void setText(String value) {
        var normalized = value.trim().toLowerCase(Locale.ROOT);
        if (!normalized.equals(text)) {
            text = normalized;
            refilter();
        }
    }

    public int boundary(int tick) {
        return TickLogIndex.firstAfter(filtered, tick);
    }

    private void scan(List<? extends TickLogRow> rows) {
        var added = false;
        for (var row : rows) {
            var category = row.category();
            if (known.add(category)) {
                if (kind.selectedByDefault().test(category)) selected.add(category);
                added = true;
            }
        }
        if (added) {
            categories.setAll(known);
        }
    }

    private boolean accepts(TickLogRow row) {
        return selected.contains(row.category()) && (text.isEmpty() || row.matches(text));
    }

    private void refilter() {
        filtered.setPredicate(this::accepts);
    }

}
