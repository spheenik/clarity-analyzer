package skadistats.clarity.analyzer.main;

import javafx.beans.value.ChangeListener;
import javafx.scene.control.TableRow;
import skadistats.clarity.analyzer.replay.ObservableModifier;

class ModifierTableRow extends TableRow<ObservableModifier> {

    private final RowFlash flash = new RowFlash(() -> this);
    private final ChangeListener<Number> changeListener = (obs, oldVal, newVal) -> flash.playFrom(getItem().getLastChangedAtMillis());

    @Override
    protected void updateItem(ObservableModifier item, boolean empty) {
        var previous = getItem();
        if (previous != null) {
            previous.changeCountProperty().removeListener(changeListener);
        }
        super.updateItem(item, empty);
        if (item != null && !empty) {
            item.changeCountProperty().addListener(changeListener);
            flash.playFrom(item.getLastChangedAtMillis());
        } else {
            flash.clear();
        }
    }

}
