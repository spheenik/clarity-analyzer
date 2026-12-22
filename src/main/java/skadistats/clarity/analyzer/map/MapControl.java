package skadistats.clarity.analyzer.map;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;
import javafx.collections.ListChangeListener;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;
import skadistats.clarity.analyzer.map.binding.BindingGenerator;
import skadistats.clarity.analyzer.map.binding.Cs2BindingGenerator;
import skadistats.clarity.analyzer.map.binding.CsgoBindingGenerator;
import skadistats.clarity.analyzer.map.binding.DeadlockBindingGenerator;
import skadistats.clarity.analyzer.map.binding.DotaS1BindingGenerator;
import skadistats.clarity.analyzer.map.binding.DotaS2BindingGenerator;
import skadistats.clarity.analyzer.map.icon.EntityIcon;
import skadistats.clarity.analyzer.replay.ObservableEntity;
import skadistats.clarity.analyzer.replay.ObservableEntityList;

import java.util.List;
import java.util.function.Consumer;

import static javafx.beans.binding.Bindings.createDoubleBinding;

public class MapControl extends Region {

    private final ObjectProperty<ObservableEntityList> entityList = new SimpleObjectProperty<>();
    private final ListChangeListener<ObservableEntity> entityListChanged = this::onEntityListChanged;
    private final IconContainer iconContainer;
    private EntityIcon[] mapEntities;
    private BindingGenerator bindingGenerator;
    private Consumer<ObservableEntity> onEntityClicked;

    public MapControl() {
        iconContainer = new IconContainer();
        getChildren().add(iconContainer);
        entityList.addListener(this::onEntityListSet);
    }

    private void onEntityListSet(ObservableValue<? extends ObservableEntityList> observable, ObservableEntityList oldList, ObservableEntityList newList) {
        if (oldList != null) {
            oldList.removeListener(entityListChanged);
        }
        iconContainer.icons.getChildren().clear();
        if (newList == null) {
            return;
        }
        bindingGenerator = determineBindingGenerator(newList);
        if (bindingGenerator != null) {
            mapEntities = new EntityIcon[newList.size()];
            newList.addListener(entityListChanged);
            add(0, newList);
        }
    }

    private BindingGenerator determineBindingGenerator(ObservableEntityList entityList) {
        switch (entityList.getEngineType().getId()) {
            case DOTA_S1:
                return new DotaS1BindingGenerator(entityList);
            case DOTA_S2:
                return new DotaS2BindingGenerator(entityList);
            case CSGO:
                return new CsgoBindingGenerator(entityList);
            case CS2:
                return new Cs2BindingGenerator(entityList);
            case DEADLOCK:
                return new DeadlockBindingGenerator(entityList);
            default:
                return null;
        }
    }

    private void onEntityListChanged(ListChangeListener.Change<? extends ObservableEntity> change) {
        while (change.next()) {
            if (change.wasUpdated()) {
                for (var i = change.getFrom(); i < change.getTo(); i++) {
                    var icon = mapEntities[i];
                    if (icon == null || icon.getEntity() != change.getList().get(i)) {
                        clear(i, i + 1);
                        add(i, change.getList().subList(i, i + 1));
                    }
                }
            } else if (change.wasPermutated() || change.wasReplaced()) {
                clear(change.getFrom(), change.getTo());
                add(change.getFrom(), change.getList().subList(change.getFrom(), change.getTo()));
            } else if (change.wasRemoved()) {
                clear(change.getFrom(), change.getFrom() + change.getRemovedSize());
            } else if (change.wasAdded()) {
                add(change.getFrom(), change.getAddedSubList());
            }
        }
    }

    private void add(int from, List<? extends ObservableEntity> entities) {
        for (var i = 0; i < entities.size(); i++) {
            var oe = entities.get(i);
            var cls = oe.getDtClass();
            if (cls == null) {
                continue;
            }
            EntityIcon icon = bindingGenerator.createEntityIcon(oe);
            if (icon == null) {
                continue;
            }
            mapEntities[from + i] = icon;
            if (icon.isBackground()) {
                iconContainer.icons.getChildren().add(0, icon.getShape());
            } else {
                icon.getShape().setCursor(Cursor.HAND);
                icon.getShape().setOnMouseClicked(e -> onEntityClicked.accept(oe));
                iconContainer.icons.getChildren().add(icon.getShape());
            }
        }
    }

    private void clear(int from, int to) {
        for (var i = from; i < to; i++) {
            if (mapEntities[i] != null) {
                iconContainer.icons.getChildren().remove(mapEntities[i].getShape());
                mapEntities[i] = null;
            }
        }
    }

    public void setOnEntityClicked(Consumer<ObservableEntity> onEntityClicked) {
        this.onEntityClicked = onEntityClicked;
    }

    public ObservableEntityList getEntityList() {
        return entityList.get();
    }

    public ObjectProperty<ObservableEntityList> entityListProperty() {
        return entityList;
    }

    public class IconContainer extends Group {

        private final Rectangle background;
        private final Group icons;

        private final Translate translate = new Translate();
        private final Scale scale = new Scale();

        public IconContainer() {
            background = new Rectangle();
            background.setFill(Color.gray(0.1));
            getChildren().add(background);
            icons = new Group();
            getChildren().add(icons);

            getTransforms().add(scale);
            getTransforms().add(translate);

            icons.layoutBoundsProperty().addListener((observable, oldValue, newValue) -> {
                background.setX(newValue.getMinX());
                background.setY(newValue.getMinY());
                background.setWidth(newValue.getWidth());
                background.setHeight(newValue.getHeight());
            });

            var scaleBinding = createDoubleBinding(
                    () -> {
                        var b = icons.getLayoutBounds();
                        return Math.min(getWidth() / b.getWidth(), getHeight() / b.getHeight());
                    },
                    widthProperty(),
                    heightProperty(),
                    layoutBoundsProperty()
            );
            scale.xProperty().bind(scaleBinding);
            scale.yProperty().bind(scaleBinding);

            translate.xProperty().bind(createDoubleBinding(
                    () -> {
                        var b = icons.getLayoutBounds();
                        return -b.getMinX() + (getWidth() / scaleBinding.get() - b.getWidth()) * 0.5;
                    },
                    layoutBoundsProperty(),
                    scaleBinding
            ));
            translate.yProperty().bind(createDoubleBinding(
                    () -> {
                        var b = icons.getLayoutBounds();
                        return -b.getMinY() + (getHeight() / scaleBinding.get() - b.getHeight()) * 0.5;
                    },
                    layoutBoundsProperty(),
                    scaleBinding
            ));
        }

    }

}
