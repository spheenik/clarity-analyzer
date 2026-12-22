package skadistats.clarity.analyzer.replay;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import skadistats.clarity.model.StringTable;
import skadistats.clarity.processor.stringtables.OnStringTableClear;
import skadistats.clarity.processor.stringtables.OnStringTableCreated;
import skadistats.clarity.processor.stringtables.OnStringTableEntry;
import skadistats.clarity.processor.stringtables.OnStringTableTruncated;
import skadistats.clarity.protobuf.ByteString;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class ObservableStringTables {

    public static class Entry {
        private final int index;
        private final String key;
        private final ObjectProperty<ByteString> value;

        private Entry(int index, String key, ByteString value) {
            this.index = index;
            this.key = key;
            this.value = new SimpleObjectProperty<>(value);
        }

        public int getIndex() {
            return index;
        }

        public String getKey() {
            return key;
        }

        public ByteString getValue() {
            return value.get();
        }

        public ObjectProperty<ByteString> valueProperty() {
            return value;
        }
    }

    public static class Table {
        private final String name;
        private final IntegerProperty entryCount = new SimpleIntegerProperty();
        private final ObservableList<Entry> entries = FXCollections.observableArrayList();
        private final ObservableList<Entry> entriesView = FXCollections.unmodifiableObservableList(entries);

        private Table(String name) {
            this.name = name;
        }

        public String getName() {
            return name;
        }

        public int getEntryCount() {
            return entryCount.get();
        }

        public IntegerProperty entryCountProperty() {
            return entryCount;
        }

        public ObservableList<Entry> getEntries() {
            return entriesView;
        }

        private void put(int index, String key, ByteString value) {
            if (index == entries.size()) {
                entries.add(new Entry(index, key, value));
            } else {
                var row = entries.get(index);
                if (row.key.equals(key)) {
                    if (!Objects.equals(row.value.get(), value)) {
                        row.value.set(value);
                    }
                    return;
                }
                entries.set(index, new Entry(index, key, value));
            }
            entryCount.set(entries.size());
        }

        private void truncate(int entryCount) {
            if (entryCount < entries.size()) {
                entries.remove(entryCount, entries.size());
                this.entryCount.set(entryCount);
            }
        }
    }

    private final UiBatch uiBatch;
    private final ObservableList<Table> tables = FXCollections.observableArrayList();
    private final ObservableList<Table> tablesView = FXCollections.unmodifiableObservableList(tables);
    private final Map<String, Table> byName = new HashMap<>();

    public ObservableStringTables(UiBatch uiBatch) {
        this.uiBatch = uiBatch;
    }

    public ObservableList<Table> getTables() {
        return tablesView;
    }

    private Table row(String name) {
        return byName.computeIfAbsent(name, n -> {
            var row = new Table(n);
            tables.add(row);
            return row;
        });
    }

    @OnStringTableCreated
    protected void onCreated(int numTables, StringTable table) {
        var name = table.getName();
        uiBatch.add(() -> row(name).truncate(0));
    }

    @OnStringTableEntry("*")
    protected void onEntry(StringTable table, int index, String key, ByteString value) {
        var name = table.getName();
        uiBatch.add(() -> row(name).put(index, key, value));
    }

    @OnStringTableTruncated("*")
    protected void onTruncated(StringTable table, int entryCount) {
        var name = table.getName();
        uiBatch.add(() -> row(name).truncate(entryCount));
    }

    @OnStringTableClear
    protected void onClear() {
        uiBatch.add(() -> {
            byName.clear();
            tables.clear();
        });
    }

}
