package skadistats.clarity.analyzer.main;

import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.value.ObservableBooleanValue;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;
import skadistats.clarity.analyzer.replay.ReplayController;
import skadistats.clarity.analyzer.replay.TickLogFilter;
import skadistats.clarity.analyzer.replay.TickLogIndex;
import skadistats.clarity.analyzer.replay.TickLogRow;

public class TickLogView {

    private static final String LATER_STYLE = "-fx-text-fill: #9a9a9a;";
    private static final String BOUNDARY_COLOR = "#0096c9";
    private static final String MONOSPACE = "-fx-font-family: monospace;";
    private static final int FOLLOW_MARGIN_ROWS = 2;

    @FXML
    private TextField textFilter;

    @FXML
    private FlowPane categoryChips;

    @FXML
    private CheckBox followCheck;

    @FXML
    private TableView<TickLogRow> logTable;

    @FXML
    private TableColumn<TickLogRow, String> timeColumn;

    @FXML
    private TableColumn<TickLogRow, String> categoryColumn;

    @FXML
    private TableColumn<TickLogRow, String> textColumn;

    @FXML
    private Label footer;

    private ReplayController replayController;
    private final ObservableList<TickLogRow> noRows = FXCollections.emptyObservableList();
    private final IntegerProperty boundary = new SimpleIntegerProperty();
    private final IntegerProperty itemCount = new SimpleIntegerProperty();
    private ObservableBooleanValue active;
    private TickLogFilter filter;
    private boolean scrollPending;

    public void init(ReplayController replayController, ReadOnlyObjectProperty<TickLogIndex> indexProperty, ObservableBooleanValue active) {
        this.replayController = replayController;
        this.active = active;

        timeColumn.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().time()));
        timeColumn.setStyle(MONOSPACE);
        categoryColumn.setCellValueFactory(f -> new ReadOnlyStringWrapper(f.getValue().category()));
        textColumn.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().text()));
        logTable.setRowFactory(t -> new LogRow());

        textFilter.textProperty().addListener((v, o, n) -> {
            if (filter != null) filter.setText(n);
        });
        followCheck.selectedProperty().addListener((v, o, n) -> {
            if (n) requestFollow();
        });
        replayController.tickProperty().addListener((v, o, n) -> updateBoundary(false));
        active.addListener((v, o, n) -> {
            if (n) updateBoundary(true);
        });
        indexProperty.addListener((v, o, n) -> attach(n));
        attach(indexProperty.get());
    }

    private void attach(TickLogIndex index) {
        categoryChips.getChildren().clear();
        if (index == null) {
            filter = null;
            logTable.setItems(noRows);
            boundary.set(0);
            itemCount.set(0);
            footer.setText("");
            return;
        }
        textFilter.setPromptText(index.getKind().filterPrompt());
        timeColumn.setText(index.getKind().timeTitle());
        categoryColumn.setText(index.getKind().categoryTitle());
        filter = new TickLogFilter(index);
        filter.setText(textFilter.getText());
        filter.getCategories().addListener((ListChangeListener<String>) c -> rebuildChips());
        filter.getFiltered().addListener((ListChangeListener<TickLogRow>) c -> updateBoundary(true));
        rebuildChips();
        logTable.setItems(filter.getFiltered());
        updateBoundary(true);
    }

    private void rebuildChips() {
        var current = filter;
        categoryChips.getChildren().setAll(current.getCategories().stream().map(category -> {
            var chip = new ToggleButton(category);
            chip.setSelected(current.isSelected(category));
            chip.selectedProperty().addListener((v, o, n) -> current.setSelected(category, n));
            return chip;
        }).toList());
    }

    private void updateBoundary(boolean listChanged) {
        if (!active.get() || filter == null) return;
        var items = filter.getFiltered();
        var tick = replayController.tickProperty().get();
        footer.setText(items.size() + " entries · blue line = current tick " + tick + " · grey = later · double-click seeks");
        var newBoundary = filter.boundary(tick);
        if (newBoundary == boundary.get() && !listChanged) return;
        itemCount.set(items.size());
        boundary.set(newBoundary);
        requestFollow();
    }

    private void requestFollow() {
        if (!followCheck.isSelected() || scrollPending) return;
        scrollPending = true;
        Platform.runLater(() -> {
            scrollPending = false;
            if (followCheck.isSelected()) followBoundary();
        });
    }

    private void followBoundary() {
        var target = Math.min(boundary.get(), logTable.getItems().size() - 1);
        if (target < 0) return;
        var flow = logTable.lookup(".virtual-flow") instanceof VirtualFlow<?> f ? f : null;
        var first = flow == null ? null : flow.getFirstVisibleCell();
        var last = flow == null ? null : flow.getLastVisibleCell();
        if (first != null && last != null
                && target >= first.getIndex() + FOLLOW_MARGIN_ROWS
                && target <= last.getIndex() - FOLLOW_MARGIN_ROWS) {
            return;
        }
        var visibleRows = first == null || last == null ? 20 : last.getIndex() - first.getIndex();
        logTable.scrollTo(Math.max(0, target - visibleRows / 2));
    }

    private class LogRow extends TableRow<TickLogRow> {

        private final InvalidationListener styleListener = o -> applyStyle();

        LogRow() {
            setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && !isEmpty() && getItem() != null) {
                    replayController.seekTo(getItem().tick());
                }
            });
            var weakListener = new WeakInvalidationListener(styleListener);
            boundary.addListener(weakListener);
            itemCount.addListener(weakListener);
        }

        @Override
        protected void updateItem(TickLogRow item, boolean empty) {
            super.updateItem(item, empty);
            applyStyle();
        }

        @Override
        public void updateIndex(int i) {
            super.updateIndex(i);
            applyStyle();
        }

        private void applyStyle() {
            var i = getIndex();
            if (isEmpty() || i < 0) {
                setStyle(null);
                return;
            }
            var b = boundary.get();
            var style = new StringBuilder();
            if (i >= b) style.append(LATER_STYLE);
            if (i == b) {
                style.append("-fx-border-color: ").append(BOUNDARY_COLOR).append(" transparent transparent transparent; -fx-border-width: 2 0 0 0;");
            } else if (b > 0 && i == b - 1 && b == itemCount.get()) {
                style.append("-fx-border-color: transparent transparent ").append(BOUNDARY_COLOR).append(" transparent; -fx-border-width: 0 0 2 0;");
            }
            setStyle(style.toString());
        }

    }

}
