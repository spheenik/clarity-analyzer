package skadistats.clarity.analyzer.replay;

import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import skadistats.clarity.processor.modifiers.Modifier;

public class ObservableModifier {

    private final int serial;
    private final ReadOnlyObjectWrapper<Modifier> modifier;
    private final ReadOnlyIntegerWrapper changeCount = new ReadOnlyIntegerWrapper();
    private long lastChangedAtMillis;

    ObservableModifier(Modifier modifier) {
        this.serial = modifier.getSerial();
        this.modifier = new ReadOnlyObjectWrapper<>(modifier);
    }

    public int getSerial() {
        return serial;
    }

    public Modifier getModifier() {
        return modifier.get();
    }

    public ReadOnlyObjectProperty<Modifier> modifierProperty() {
        return modifier.getReadOnlyProperty();
    }

    public ReadOnlyIntegerProperty changeCountProperty() {
        return changeCount.getReadOnlyProperty();
    }

    public long getLastChangedAtMillis() {
        return lastChangedAtMillis;
    }

    void update(Modifier modifier) {
        lastChangedAtMillis = System.currentTimeMillis();
        this.modifier.set(modifier);
        changeCount.set(changeCount.get() + 1);
    }

    void renew(Modifier modifier) {
        this.modifier.set(modifier);
    }

}
