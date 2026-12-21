package skadistats.clarity.analyzer.main;

import javafx.geometry.Insets;
import javafx.scene.control.Hyperlink;
import skadistats.clarity.analyzer.replay.ObservableEntityList;

import java.util.function.IntConsumer;
import java.util.function.Supplier;

class EntityLink extends Hyperlink {

    private final Supplier<ObservableEntityList> entityList;
    private Integer handle;

    EntityLink(Supplier<ObservableEntityList> entityList, IntConsumer navigate) {
        this.entityList = entityList;
        setPadding(new Insets(0, 1, 0, 1));
        setOnAction(event -> {
            if (handle != null && !isEmpty(handle)) {
                navigate.accept(handle);
            }
        });
    }

    boolean isEmpty(Integer handle) {
        var list = entityList.get();
        return handle == null || list == null || handle == list.getEngineType().emptyHandle();
    }

    void setHandle(Integer handle) {
        this.handle = handle;
        setDisable(isEmpty(handle));
        if (handle == null) {
            setText("");
            return;
        }
        var list = entityList.get();
        if (list == null || isEmpty(handle)) {
            setText(String.valueOf(handle));
            return;
        }
        var text = "#" + list.getEngineType().indexForHandle(handle);
        var entity = list.byHandle(handle);
        if (entity != null && entity.getDtClass() != null) {
            var name = entity.getName();
            text += " " + name.substring(name.lastIndexOf('_') + 1);
        }
        setText(text);
    }

}
