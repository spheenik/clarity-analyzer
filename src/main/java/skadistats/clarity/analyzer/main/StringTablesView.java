package skadistats.clarity.analyzer.main;

import com.tobiasdiez.easybind.EasyBind;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import skadistats.clarity.analyzer.replay.ObservableStringTables.Entry;
import skadistats.clarity.analyzer.replay.ObservableStringTables.Table;
import skadistats.clarity.analyzer.replay.ReplayController;
import skadistats.clarity.analyzer.util.HexDump;
import skadistats.clarity.protobuf.ByteString;

import static javafx.beans.binding.Bindings.createObjectBinding;
import static javafx.beans.binding.Bindings.createStringBinding;

public class StringTablesView {

    private static final int VALUE_START_BYTES = 16;
    private static final String RIGHT = "-fx-alignment: CENTER-RIGHT;";
    private static final String MONOSPACE = "-fx-font-family: monospace;";

    @FXML
    private TextField tableNameFilter;

    @FXML
    private TableView<Table> tableTable;

    @FXML
    private TableColumn<Table, String> tableNameColumn;

    @FXML
    private TableColumn<Table, Number> tableEntriesColumn;

    @FXML
    private Label entriesTitle;

    @FXML
    private TextField entryKeyFilter;

    @FXML
    private TableView<Entry> entryTable;

    @FXML
    private TableColumn<Entry, Number> entryIndexColumn;

    @FXML
    private TableColumn<Entry, String> entryKeyColumn;

    @FXML
    private TableColumn<Entry, String> entryBytesColumn;

    @FXML
    private TableColumn<Entry, String> entryValueColumn;

    @FXML
    private Label hexTitle;

    @FXML
    private TextArea hexDump;

    public void init(ReplayController replayController) {
        var tables = createObjectBinding(() -> {
                var src = replayController.getStringTables();
                if (src == null) return FXCollections.<Table>emptyObservableList();
                var filtered = new FilteredList<>(src.getTables());
                filtered.predicateProperty().bind(createObjectBinding(
                        () -> {
                            var filter = tableNameFilter.getText().toLowerCase();
                            return t -> filter.isEmpty() || t.getName().toLowerCase().contains(filter);
                        },
                        tableNameFilter.textProperty()
                ));
                return (ObservableList<Table>) filtered;
            },
            replayController.stringTablesProperty()
        );
        tableTable.itemsProperty().bind(tables);

        tableNameColumn.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().getName()));
        tableEntriesColumn.setCellValueFactory(f -> f.getValue().entryCountProperty());
        tableEntriesColumn.setStyle(RIGHT);

        var selectedTable = tableTable.getSelectionModel().selectedItemProperty();
        var entries = createObjectBinding(() -> {
                var table = selectedTable.get();
                if (table == null) return FXCollections.<Entry>emptyObservableList();
                var filtered = new FilteredList<>(table.getEntries());
                filtered.predicateProperty().bind(createObjectBinding(
                        () -> {
                            var filter = entryKeyFilter.getText().toLowerCase();
                            return e -> filter.isEmpty() || e.getKey().toLowerCase().contains(filter);
                        },
                        entryKeyFilter.textProperty()
                ));
                return (ObservableList<Entry>) filtered;
            },
            selectedTable
        );
        entryTable.itemsProperty().bind(entries);

        var tableName = selectedTable.map(Table::getName);
        var tableCount = selectedTable.flatMap(Table::entryCountProperty);
        entriesTitle.textProperty().bind(createStringBinding(
                () -> tableName.getValue() == null ? "" : tableName.getValue() + "  " + tableCount.getValue() + " entries — at tick " + replayController.tickProperty().get(),
                tableName, tableCount, replayController.tickProperty()
        ));

        entryIndexColumn.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().getIndex()));
        entryIndexColumn.setStyle(RIGHT);
        entryKeyColumn.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().getKey()));
        entryBytesColumn.setCellValueFactory(f -> f.getValue().valueProperty().map(v -> Integer.toString(v.size())));
        entryBytesColumn.setStyle(RIGHT);
        entryValueColumn.setCellValueFactory(f -> f.getValue().valueProperty().map(v -> HexDump.start(v, VALUE_START_BYTES)));
        entryValueColumn.setStyle(MONOSPACE);

        var selectedEntry = entryTable.getSelectionModel().selectedItemProperty();
        EasyBind.subscribe(selectedEntry.flatMap(Entry::valueProperty), this::showValue);
        hexTitle.textProperty().bind(createStringBinding(() -> {
                var entry = selectedEntry.get();
                if (entry == null) return "";
                var value = entry.getValue();
                return "Entry " + entry.getIndex() + "  " + (value == null ? "no value" : value.size() + " bytes");
            },
            selectedEntry, selectedEntry.flatMap(Entry::valueProperty)
        ));
    }

    private void showValue(ByteString value) {
        hexDump.setText(value == null ? "" : HexDump.dump(value));
    }

}
