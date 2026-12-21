package skadistats.clarity.analyzer.main;

import javafx.scene.control.TableCell;
import skadistats.clarity.analyzer.replay.ObservableEntityList;
import skadistats.clarity.analyzer.replay.ObservableModifier;

import java.util.function.IntConsumer;
import java.util.function.Supplier;

class EntityLinkTableCell extends TableCell<ObservableModifier, Integer> {

    private final EntityLink link;

    EntityLinkTableCell(Supplier<ObservableEntityList> entityList, IntConsumer navigate) {
        link = new EntityLink(entityList, navigate);
    }

    @Override
    protected void updateItem(Integer handle, boolean empty) {
        super.updateItem(handle, empty);
        if (empty || link.isEmpty(handle)) {
            setGraphic(null);
            return;
        }
        link.setHandle(handle);
        setGraphic(link);
    }

}
