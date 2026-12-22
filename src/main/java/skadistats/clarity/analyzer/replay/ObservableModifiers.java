package skadistats.clarity.analyzer.replay;

import javafx.beans.Observable;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import skadistats.clarity.model.EngineId;
import skadistats.clarity.processor.modifiers.Modifier;
import skadistats.clarity.processor.modifiers.OnModifierAdded;
import skadistats.clarity.processor.modifiers.OnModifierChanged;
import skadistats.clarity.processor.modifiers.OnModifierRemoved;
import skadistats.clarity.processor.modifiers.OnModifierRenewed;
import skadistats.clarity.processor.modifiers.UsesModifiers;

import java.util.HashMap;
import java.util.Map;

@UsesModifiers
public class ObservableModifiers {

    private final ObservableEntityList entityList;
    private final UiBatch uiBatch;
    private final ObservableList<ObservableModifier> all = FXCollections.observableArrayList(row -> new Observable[]{row.modifierProperty()});
    private final ObservableList<ObservableModifier> allView = FXCollections.unmodifiableObservableList(all);
    private final Map<Integer, ObservableModifier> bySerial = new HashMap<>();
    private final Map<Integer, IntegerProperty> counts = new HashMap<>();

    private ObservableModifiers(ObservableEntityList entityList, UiBatch uiBatch) {
        this.entityList = entityList;
        this.uiBatch = uiBatch;
    }

    public static boolean isSupported(EngineId engineId) {
        return switch (engineId) {
            case DOTA_S1, DOTA_S2, DEADLOCK -> true;
            default -> false;
        };
    }

    public static ObservableModifiers createFor(ObservableEntityList entityList, UiBatch uiBatch) {
        return isSupported(entityList.getEngineType().getId()) ? new ObservableModifiers(entityList, uiBatch) : null;
    }

    public ObservableList<ObservableModifier> getAll() {
        return allView;
    }

    public ObservableModifier getBySerial(int serial) {
        return bySerial.get(serial);
    }

    public IntegerProperty countProperty(int handle) {
        return counts.computeIfAbsent(handle, h -> new SimpleIntegerProperty());
    }

    public IntegerProperty countProperty(ObservableEntity entity) {
        return countProperty(handleOf(entity));
    }

    public int handleOf(ObservableEntity entity) {
        return entityList.getEngineType().handleForIndexAndSerial(entity.getIndex(), entity.getSerial());
    }

    private void adjustCount(int handle, int delta) {
        var count = countProperty(handle);
        count.set(count.get() + delta);
    }

    @OnModifierAdded
    protected void onAdded(Modifier modifier) {
        uiBatch.add(() -> {
            var row = new ObservableModifier(modifier);
            bySerial.put(row.getSerial(), row);
            all.add(row);
            adjustCount(modifier.getParent(), 1);
        });
    }

    @OnModifierChanged
    protected void onChanged(Modifier previous, Modifier current) {
        uiBatch.add(() -> {
            var row = bySerial.get(current.getSerial());
            var oldParent = row.getModifier().getParent();
            row.update(current);
            if (oldParent != current.getParent()) {
                adjustCount(oldParent, -1);
                adjustCount(current.getParent(), 1);
            }
        });
    }

    @OnModifierRenewed
    protected void onRenewed(Modifier previous, Modifier current) {
        uiBatch.add(() -> bySerial.get(current.getSerial()).renew(current));
    }

    @OnModifierRemoved
    protected void onRemoved(Modifier modifier) {
        uiBatch.add(() -> {
            var row = bySerial.remove(modifier.getSerial());
            all.remove(row);
            adjustCount(row.getModifier().getParent(), -1);
        });
    }

}
