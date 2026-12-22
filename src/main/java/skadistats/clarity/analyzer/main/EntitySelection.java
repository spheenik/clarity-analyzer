package skadistats.clarity.analyzer.main;

import javafx.beans.InvalidationListener;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.scene.control.TableView;
import skadistats.clarity.analyzer.replay.ObservableEntity;
import skadistats.clarity.analyzer.replay.ObservableEntityList;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Filters the entity table and keeps the selection on the selected entity slot while rows come and go.
 * The selection model of the table only tracks a row index, which ends up on another entity when several
 * rows change at once.
 */
class EntitySelection {

    private final TableView<ObservableEntity> table;
    private final ReadOnlyObjectWrapper<ObservableEntity> selected = new ReadOnlyObjectWrapper<>();
    private final ListChangeListener<ObservableEntity> beforeFiltering = c -> updating = true;
    private final ListChangeListener<ObservableEntity> afterFiltering = c -> restoreSelection();

    private ObservableEntityList source;
    private FilteredList<ObservableEntity> filtered;
    private Predicate<ObservableEntity> filter;
    private int slot = -1;
    private boolean updating;

    EntitySelection(TableView<ObservableEntity> table, Consumer<ObservableEntity> onUserSelection) {
        this.table = table;
        // all empty slots are equal, so a change listener would miss a selection moving between them
        var selectedItem = table.getSelectionModel().selectedItemProperty();
        selectedItem.addListener((InvalidationListener) o -> {
            var entity = selectedItem.get();
            if (updating) return;
            slot = entity != null ? entity.getIndex() : -1;
            selected.set(entity);
            if (entity != null) onUserSelection.accept(entity);
        });
    }

    ReadOnlyObjectProperty<ObservableEntity> selectedProperty() {
        return selected.getReadOnlyProperty();
    }

    void setSource(ObservableEntityList newSource) {
        if (source != null) {
            source.removeListener(beforeFiltering);
            source.removeListener(afterFiltering);
        }
        source = newSource;
        slot = -1;
        updating = true;
        if (source == null) {
            filtered = null;
            table.setItems(FXCollections.emptyObservableList());
        } else {
            source.addListener(beforeFiltering);
            filtered = new FilteredList<>(source, keepingSelected());
            source.addListener(afterFiltering);
            table.setItems(filtered);
        }
        restoreSelection();
    }

    void setFilter(Predicate<ObservableEntity> filter) {
        this.filter = filter;
        if (filtered != null) refilter();
    }

    void select(ObservableEntity entity) {
        slot = entity.getIndex();
        refilter();
        table.scrollTo(table.getSelectionModel().getSelectedIndex());
    }

    private void refilter() {
        updating = true;
        filtered.setPredicate(keepingSelected());
        restoreSelection();
    }

    private Predicate<ObservableEntity> keepingSelected() {
        var filter = this.filter;
        return e -> (e.getIndex() == slot && e.getDtClass() != null) || filter.test(e);
    }

    private void restoreSelection() {
        var model = table.getSelectionModel();
        var row = slot >= 0 ? filtered.getViewIndex(slot) : -1;
        if (row < 0) {
            slot = -1;
            model.clearSelection();
        } else if (model.getSelectedIndex() != row || model.getSelectedItem() != filtered.get(row)) {
            model.clearAndSelect(row);
        }
        updating = false;
        selected.set(row < 0 ? null : filtered.get(row));
    }

}
