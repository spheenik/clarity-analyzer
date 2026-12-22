package skadistats.clarity.analyzer.replay;

import javafx.beans.binding.ObjectBinding;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import skadistats.clarity.analyzer.util.TickHelper;
import skadistats.clarity.model.FieldPath;
import skadistats.clarity.util.FieldPathUtil;

import skadistats.clarity.analyzer.util.StringUtil;

import java.util.Arrays;
import java.util.function.Supplier;

import static javafx.beans.binding.Bindings.createStringBinding;

public class ObservableEntityProperty implements Comparable<FieldPath> {

    private final ReadOnlyObjectProperty<FieldPath> fieldPath;
    private final ReadOnlyObjectProperty<ObservableEntityCellType> cellType;
    private final ReadOnlyStringWrapper type;
    private final ReadOnlyStringProperty name;
    private final ObjectBinding<Object> value;
    private final StringBinding valueAsString;
    private int lastChangedAtTick;
    private long lastChangedAtMillis;

    public ObservableEntityProperty(FieldPath fp, ObservableEntityCellType cellType, String type, String name, Supplier<Object> valueSupplier) {
        this.fieldPath = new ReadOnlyObjectWrapper<>(fp);
        this.cellType = new ReadOnlyObjectWrapper<>(cellType);
        this.type = new ReadOnlyStringWrapper(type);
        this.name = new ReadOnlyStringWrapper(name);
        this.value = new ObjectBinding<>() {
            @Override
            protected Object computeValue() {
                return valueSupplier.get();
            }
        };
        this.valueAsString = createStringBinding(
                () -> {
                    var v = value.get();
                    if (v == null) {
                        return "<NULL>";
                    } else if (v instanceof Object[]) {
                        return Arrays.toString((Object[]) v);
                    } else {
                        return v.toString();
                    }
                },
                this.value
        );
        this.lastChangedAtTick = TickHelper.currentTick;
    }

    void markChanged() {
        lastChangedAtTick = TickHelper.currentTick;
        lastChangedAtMillis = System.currentTimeMillis();
    }

    public FieldPath getFieldPath() {
        return fieldPath.get();
    }

    public ReadOnlyObjectProperty<FieldPath> fieldPathProperty() {
        return fieldPath;
    }

    public ObservableEntityCellType getCellType() {
        return cellType.get();
    }

    public ReadOnlyObjectProperty<ObservableEntityCellType> cellTypeProperty() {
        return cellType;
    }

    public String getType() {
        return type.get();
    }

    public ReadOnlyStringWrapper typeProperty() {
        return type;
    }

    public String getName() {
        return name.get();
    }

    public ReadOnlyStringProperty nameProperty() {
        return name;
    }

    public boolean nameContains(String text) {
        return StringUtil.containsIgnoreCase(getName(), text);
    }

    public Object getValue() {
        return value.get();
    }

    public ObjectBinding<Object> valueProperty() {
        return value;
    }

    public String getValueAsString() {
        return valueAsString.get();
    }

    public StringBinding valueAsStringProperty() {
        return valueAsString;
    }

    public int getLastChangedAtTick() {
        return lastChangedAtTick;
    }

    public long getLastChangedAtMillis() {
        return lastChangedAtMillis;
    }

    @Override
    public int compareTo(FieldPath other) {
        return FieldPathUtil.compare(getFieldPath(), other);
    }

    @Override
    public String toString() {
        return String.format("%s %s", getFieldPath(), name.get());
    }

}
