package skadistats.clarity.analyzer.main;

import com.tobiasdiez.easybind.EasyBind;
import javafx.application.Platform;
import javafx.beans.binding.ObjectBinding;
import javafx.beans.property.ListProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleListProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.stage.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import skadistats.clarity.analyzer.Analyzer;
import skadistats.clarity.analyzer.map.MapControl;
import skadistats.clarity.analyzer.replay.NavigationController;
import skadistats.clarity.analyzer.replay.ObservableEntity;
import skadistats.clarity.analyzer.replay.ObservableEntityCellType;
import skadistats.clarity.analyzer.replay.ObservableEntityProperty;
import skadistats.clarity.analyzer.replay.ObservableModifier;
import skadistats.clarity.analyzer.replay.ObservableModifiers;
import skadistats.clarity.analyzer.replay.ReplayController;
import skadistats.clarity.analyzer.util.TickHelper;
import skadistats.clarity.processor.modifiers.Modifier;
import skadistats.clarity.protobuf.Descriptors;

import java.io.File;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;

import static javafx.beans.binding.Bindings.createBooleanBinding;
import static javafx.beans.binding.Bindings.createObjectBinding;
import static javafx.beans.binding.Bindings.createStringBinding;
import static javafx.beans.binding.Bindings.valueAt;

public class MainView implements Initializable {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    @FXML
    public GridPane rootPane;

    @FXML
    public Button buttonPlay;

    @FXML
    public Button buttonNavigateBackward;

    @FXML
    public Button buttonNavigateForward;

    @FXML
    public Slider slider;

    @FXML
    public Label labelTick;

    @FXML
    public Label labelLastTick;

    @FXML
    public TableView<ObservableEntity> entityTable;

    @FXML
    public TableView<ObservableEntityProperty> detailTable;

    @FXML
    public TextField entityNameFilter;

    @FXML
    public CheckBox hideEmptySlots;

    @FXML
    public TextField propertyNameFilter;

    @FXML
    public CheckBox onlyRecentlyUpdated;

    @FXML
    private MapControl mapControl;

    @FXML
    private SplitPane rightSplit;

    @FXML
    private Node propertyPane;

    @FXML
    private Node modifierPane;

    @FXML
    private Label modifierTitle;

    @FXML
    private TableView<ObservableModifier> modifierTable;

    @FXML
    private TableView<ModifierField> modifierFieldTable;

    private record ModifierField(String name, String value) {
    }

    private ObservableModifier fieldsOwner;

    private Preferences preferences;

    private ReplayController replayController;
    private NavigationController navigationController;

    private int keptEntityIndex = -1;
    private boolean navigating;

    private final ObjectProperty<ObservableList<ObservableEntity>> filteredEntityList = new SimpleObjectProperty<>(FXCollections.emptyObservableList());
    private final ListProperty<ObservableModifier> modifierList = new SimpleListProperty<>(FXCollections.emptyObservableList());
    private final ObjectProperty<ObservableList<ObservableEntityProperty>> filteredPropertyList = new SimpleObjectProperty<>(FXCollections.emptyObservableList());

    public void initialize(java.net.URL location, java.util.ResourceBundle resources) {
        preferences = Preferences.userNodeForPackage(this.getClass());
        replayController = new ReplayController(slider);
        navigationController = new NavigationController();
        navigationController.setOnNavigate(entity -> {
            navigating = true;
            try {
                var savedFilter = entityNameFilter.getText();
                entityNameFilter.setText("");
                entityTable.getSelectionModel().select(entity);
                entityNameFilter.setText(savedFilter);
                entityTable.scrollTo(entity);
            } finally {
                navigating = false;
            }
        });

        EasyBind.subscribe(
                entityTable.getSelectionModel().selectedItemProperty(),
                e -> {
                    keptEntityIndex = (e != null) ? e.getIndex() : -1;
                    if (!navigating && e != null && e.getDtClass() != null) {
                        navigationController.recordSelection(e);
                    }
                }
        );

        var runnerIsNull = createBooleanBinding(() -> replayController.getRunner() == null, replayController.runnerProperty());
        buttonPlay.disableProperty().bind(runnerIsNull);
        buttonPlay.textProperty().bind(EasyBind.map(replayController.playingProperty(), playing -> playing ? "⏸" : "⏵"));
        slider.disableProperty().bind(runnerIsNull);

        buttonNavigateBackward.disableProperty().bind(navigationController.canNavigateBackwardProperty().not().or(runnerIsNull));
        buttonNavigateForward.disableProperty().bind(navigationController.canNavigateForwardProperty().not().or(runnerIsNull));

        EasyBind.subscribe(replayController.entityListProperty(), navigationController::setEntityList);

        labelTick.textProperty().bind(replayController.tickProperty().asString());
        labelLastTick.textProperty().bind(replayController.lastTickProperty().asString());

        // filtered entity list
        filteredEntityList.bind(createObjectBinding(() -> {
                var src = replayController.getEntityList();
                if (src == null) return FXCollections.emptyObservableList();
                var filteredList = new FilteredList<>(src);
                filteredList.predicateProperty().bind(createObjectBinding(() -> {
                        var filter = entityNameFilter.getText();
                        var kept = keptEntityIndex;
                        return e -> {
                            if (hideEmptySlots.isSelected() && e.getDtClass() == null) {
                                return false;
                            }
                            if (e.getIndex() == kept) {
                                return true;
                            }
                            if (filter.isEmpty()) {
                                return true;
                            }
                            if (!e.getName().toLowerCase().contains(filter.toLowerCase())) {
                                return false;
                            }
                            return true;
                        };
                    },
                    entityNameFilter.textProperty(), hideEmptySlots.selectedProperty()
                ));
                return filteredList;
            },
            replayController.entityListProperty()
        ));

        // filtered property list
        filteredPropertyList.bind(createObjectBinding(() -> {
                var src = entityTable.getSelectionModel().selectedItemProperty().get();
                if (src == null) return FXCollections.emptyObservableList();
                var filteredList = new FilteredList<>(src);
                filteredList.predicateProperty().bind(createObjectBinding(() -> {
                        var filter = propertyNameFilter.getText();
                        return oe ->
                            (!onlyRecentlyUpdated.isSelected() || TickHelper.isRecent(oe.getLastChangedAtTick()))
                                && (filter.isEmpty() || oe.getName().toLowerCase().contains(filter.toLowerCase()));
                    },
                    propertyNameFilter.textProperty(), onlyRecentlyUpdated.selectedProperty(), src.recentChangesHashProperty()
                ));
                return filteredList;
            },
            entityTable.getSelectionModel().selectedItemProperty()
        ));

        entityTable.itemsProperty().bind(filteredEntityList);
        detailTable.itemsProperty().bind(filteredPropertyList);

        // entity table
        createTableCell(entityTable, "#", String.class, col ->
                col.setCellValueFactory(f -> f.getValue().indexProperty().asString())
        );
        createTableCell(entityTable, "class", String.class, col -> {
                col.setCellValueFactory(f -> {
                    ObjectBinding<? extends ObservableEntity> src = valueAt(replayController.getEntityList(), f.getValue().getIndex());
                    return createStringBinding(() -> src.get().getName(), src);
                });
                col.setCellFactory(c -> new TableCell<>() {
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty || item == null) {
                            setText(null);
                            setStyle("");
                        } else {
                            setText(item);
                            var filter = entityNameFilter.getText();
                            if (!filter.isEmpty() && !item.toLowerCase().contains(filter.toLowerCase())) {
                                setStyle("-fx-font-style: italic;");
                            } else {
                                setStyle("");
                            }
                        }
                    }
                });
        });

        var modsColumn = createTableCell(entityTable, "mods", Number.class, col -> {
                col.setPrefWidth(45);
                col.setMaxWidth(60);
                col.setCellValueFactory(f -> {
                    var modifiers = replayController.getModifiers();
                    var entity = f.getValue();
                    return modifiers == null ? null : modifiers.countProperty(entity);
                });
                col.setCellFactory(c -> new TableCell<>() {
                    {
                        setAlignment(Pos.CENTER_RIGHT);
                    }

                    @Override
                    protected void updateItem(Number item, boolean empty) {
                        super.updateItem(item, empty);
                        setText(empty || item == null || item.intValue() == 0 ? null : item.toString());
                    }
                });
        });
        modsColumn.visibleProperty().bind(replayController.modifiersProperty().isNotNull());

        // detail table
        createTableCell(detailTable, "#", String.class, col ->
                col.setCellValueFactory(f -> f.getValue().fieldPathProperty().asString())
        );
        createTableCell(detailTable, "type", String.class, col ->
                col.setCellValueFactory(f -> f.getValue().typeProperty())
        );
        createTableCell(detailTable, "name", String.class, col ->
                col.setCellValueFactory(f -> f.getValue().nameProperty())
        );
        createTableCell(detailTable, "value", ObservableEntityProperty.class, col -> {
                    col.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue()));
                    col.setCellFactory(v -> {
                        var cell = new TableCell<ObservableEntityProperty, ObservableEntityProperty>();

                        cell.graphicProperty().bind(cell.itemProperty()
                                .map(ObservableEntityProperty::getCellType)
                                .map(cellType -> {
                                    if (cellType == ObservableEntityCellType.HANDLE) {
                                        var engineType = replayController.getEntityList().getEngineType();
                                        var handleProperty = cell.itemProperty()
                                                .flatMap(ObservableEntityProperty::valueProperty)
                                                .map(value -> {
                                                    try {
                                                        return (Integer) value;
                                                    } catch (Exception e) {
                                                        return engineType.emptyHandle();
                                                    }
                                                });
                                        var link = new EntityLink(replayController::getEntityList, navigationController::navigateTo);
                                        EasyBind.subscribe(handleProperty, link::setHandle);
                                        return link;
                                    }
                                    var label = new Label();
                                    label.setPadding(new Insets(0, 1, 0, 1));
                                    label.textProperty().bind(cell.itemProperty().flatMap(ObservableEntityProperty::valueAsStringProperty));
                                    return label;
                                })
                        );

                        var flash = new RowFlash(cell::getTableRow);
                        cell.itemProperty()
                                .flatMap(ObservableEntityProperty::valueProperty)
                                .addListener((obs, oldVal, newVal) -> {
                                    var item = cell.getItem();
                                    if (item != null) {
                                        flash.playFrom(item.getLastChangedAtMillis());
                                    } else {
                                        flash.clear();
                                    }
                                });

                        return cell;
                    });
                }
        );
        detailTable.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        detailTable.setOnKeyPressed(this::handleDetailTableKeyPressed);

        initializeModifierPanel();

        // map control
        mapControl.entityListProperty().bind(replayController.entityListProperty());

        // keyboard shortcuts (LEFT/RIGHT for entity history navigation, SPACE for play/pause)
        rootPane.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getTarget() instanceof TextField) return;
            switch (e.getCode()) {
                case LEFT -> {
                    if (!buttonNavigateBackward.isDisabled()) navigationController.navigateBackward();
                    e.consume();
                }
                case RIGHT -> {
                    if (!buttonNavigateForward.isDisabled()) navigationController.navigateForward();
                    e.consume();
                }
                case SPACE -> {
                    if (!buttonPlay.isDisabled()) replayController.setPlaying(!replayController.isPlaying());
                    e.consume();
                }
            }
        });
    }

    private <S, V> TableColumn<S, V> createTableCell(TableView<S> tableView, String header, Class<V> valueClass, Consumer<TableColumn<S, V>> columnInitializer) {
        var column = new TableColumn<S, V>(header);
        tableView.getColumns().add(column);
        columnInitializer.accept(column);
        return column;
    }

    private void initializeModifierPanel() {
        var selectedEntity = entityTable.getSelectionModel().selectedItemProperty();
        var selectedHandle = createObjectBinding(() -> {
                var modifiers = replayController.getModifiers();
                var entity = selectedEntity.get();
                return modifiers == null || entity == null ? null : modifiers.handleOf(entity);
            },
            selectedEntity, replayController.modifiersProperty()
        );

        var filteredModifiers = replayController.modifiersProperty().map(modifiers -> new FilteredList<>(modifiers.getAll()));
        var sortedModifiers = filteredModifiers.map(filtered -> {
            var sorted = new SortedList<>(filtered);
            sorted.comparatorProperty().bind(modifierTable.comparatorProperty());
            return sorted;
        });
        modifierList.bind(sortedModifiers);
        modifierTable.itemsProperty().bind(modifierList);

        EasyBind.subscribe(selectedHandle, handle -> {
            filterModifiers(filteredModifiers.getValue(), handle);
        });
        EasyBind.subscribe(filteredModifiers, filtered -> filterModifiers(filtered, selectedHandle.get()));
        modifierTable.getSelectionModel().selectedItemProperty().addListener((obs, previous, current) -> {
            if (previous != null && current != null && !modifierList.contains(previous)) {
                Platform.runLater(() -> {
                    if (modifierTable.getSelectionModel().getSelectedItem() == current) {
                        modifierTable.getSelectionModel().clearSelection();
                    }
                });
            }
        });
        modifierTable.setRowFactory(t -> new ModifierTableRow());

        modifierTitle.textProperty().bind(createStringBinding(() -> {
                var entity = selectedEntity.get();
                if (entity == null) return "";
                return String.format("of #%d %s \u2014 %d active", entity.getIndex(), entity.getName(), modifierList.size());
            },
            selectedEntity, selectedEntity.flatMap(ObservableEntity::nameProperty), modifierList.sizeProperty()
        ));

        var slotColumn = createTableCell(modifierTable, "slot", Integer.class, col -> {
                col.setPrefWidth(45);
                col.setCellValueFactory(f -> f.getValue().modifierProperty().map(Modifier::getSlot));
        });
        createTableCell(modifierTable, "name", String.class, col -> {
                col.setPrefWidth(220);
                col.setCellValueFactory(f -> f.getValue().modifierProperty().map(m ->
                        m.getName() != null ? m.getName() : String.format("0x%08x", m.getTypeId())));
        });
        createTableCell(modifierTable, "stacks", Integer.class, col -> {
                col.setPrefWidth(50);
                col.setCellValueFactory(f -> f.getValue().modifierProperty().map(Modifier::getStackCount));
                col.setCellFactory(c -> numberCell(v -> v == 0 ? "" : v.toString()));
        });
        createTableCell(modifierTable, "duration", Float.class, col -> {
                col.setPrefWidth(60);
                col.setCellValueFactory(f -> f.getValue().modifierProperty().map(Modifier::getDuration));
                col.setCellFactory(c -> numberCell(v -> v == -1f ? "\u221e" : String.format("%.1f", v)));
        });
        createTableCell(modifierTable, "applied", Float.class, col -> {
                col.setPrefWidth(60);
                col.setCellValueFactory(f -> f.getValue().modifierProperty().map(Modifier::getLastAppliedTime));
                col.setCellFactory(c -> numberCell(v -> String.format("%.1f", v)));
        });
        createTableCell(modifierTable, "caster", Integer.class, col -> {
                col.setPrefWidth(90);
                col.setCellValueFactory(f -> f.getValue().modifierProperty().map(Modifier::getCaster));
                col.setCellFactory(c -> new EntityLinkTableCell(replayController::getEntityList, navigationController::navigateTo));
        });
        createTableCell(modifierTable, "ability", Integer.class, col -> {
                col.setPrefWidth(70);
                col.setCellValueFactory(f -> f.getValue().modifierProperty().map(Modifier::getAbility));
                col.setCellFactory(c -> new EntityLinkTableCell(replayController::getEntityList, navigationController::navigateTo));
        });
        slotColumn.setSortType(TableColumn.SortType.ASCENDING);
        modifierTable.getSortOrder().add(slotColumn);

        createTableCell(modifierFieldTable, "field", String.class, col ->
                col.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().name()))
        );
        createTableCell(modifierFieldTable, "value", String.class, col ->
                col.setCellValueFactory(f -> new ReadOnlyObjectWrapper<>(f.getValue().value()))
        );
        var selectedModifier = modifierTable.getSelectionModel().selectedItemProperty();
        EasyBind.subscribe(
                selectedModifier.flatMap(ObservableModifier::modifierProperty),
                m -> showFields(selectedModifier.getValue(), m == null ? List.of() : fieldsOf(m))
        );

        var rightSplitItems = rightSplit.getItems();
        EasyBind.subscribe(replayController.modifiersProperty(), modifiers -> {
            if (modifiers == null) {
                rightSplitItems.setAll(propertyPane);
            } else if (rightSplitItems.size() == 1) {
                rightSplitItems.setAll(propertyPane, modifierPane);
                rightSplit.setDividerPositions(0.8);
            }
        });
    }

    private static void filterModifiers(FilteredList<ObservableModifier> filtered, Integer handle) {
        if (filtered != null) {
            filtered.setPredicate(row -> handle != null && row.getModifier().getParent() == handle);
        }
    }

    private void showFields(ObservableModifier owner, List<ModifierField> fields) {
        var items = modifierFieldTable.getItems();
        if (owner != fieldsOwner || items.size() != fields.size()) {
            fieldsOwner = owner;
            items.setAll(fields);
            return;
        }
        for (var i = 0; i < fields.size(); i++) {
            if (!items.get(i).equals(fields.get(i))) {
                items.set(i, fields.get(i));
            }
        }
    }

    private static List<ModifierField> fieldsOf(Modifier modifier) {
        return modifier.getMessage().getAllFields().entrySet().stream()
                .map(e -> new ModifierField(
                        e.getKey().getName(),
                        e.getValue() instanceof Descriptors.EnumValueDescriptor ev ? ev.getName() : String.valueOf(e.getValue())
                ))
                .toList();
    }

    private static <V> TableCell<ObservableModifier, V> numberCell(Function<V, String> format) {
        return new TableCell<>() {
            {
                setAlignment(Pos.CENTER_RIGHT);
            }

            @Override
            protected void updateItem(V item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : format.apply(item));
            }
        };
    }

    public void actionQuit(ActionEvent actionEvent) {
        replayController.haltIfRunning();
        Analyzer.primaryStage.close();
    }

    public void actionOpen(ActionEvent actionEvent) {
        var fileChooser = new FileChooser();
        fileChooser.setTitle("Load a replay");
        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("Replay files", "*.dem"),
            new FileChooser.ExtensionFilter("All files", "*")
        );
        var dir = new File(preferences.get("fileChooserPath", "."));
        if (!dir.isDirectory()) {
            dir = new File(".");
        }
        fileChooser.setInitialDirectory(dir);
        var replayFile = fileChooser.showOpenDialog(Analyzer.primaryStage);
        if (replayFile == null) {
            return;
        }
        load(replayFile);
    }

    public void load(File replayFile) {
        preferences.put("fileChooserPath", replayFile.getParent());
        replayController.load(replayFile);
    }

    public void clickPlay(ActionEvent actionEvent) {
        replayController.setPlaying(!replayController.isPlaying());
    }

    public void navigateBackward(ActionEvent actionEvent) {
        navigationController.navigateBackward();
    }

    public void navigateForward(ActionEvent actionEvent) {
        navigationController.navigateForward();
    }

    private void handleDetailTableKeyPressed(KeyEvent e) {
        KeyCombination ctrlC = new KeyCodeCombination(KeyCode.C, KeyCodeCombination.CONTROL_DOWN);
        if (ctrlC.match(e)) {
            var cbc = new ClipboardContent();
            cbc.putString(detailTable.getSelectionModel().getSelectedIndices().stream()
                    .map(i -> detailTable.getItems().get(i))
                    .map(p -> String.format("%s %s %s", p.getFieldPath(), p.getName(), p.getValue()))
                    .collect(Collectors.joining("\n"))
            );
            Clipboard.getSystemClipboard().setContent(cbc);
        }
    }

}
