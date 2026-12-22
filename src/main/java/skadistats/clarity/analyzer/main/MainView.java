package skadistats.clarity.analyzer.main;

import com.tobiasdiez.easybind.EasyBind;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.stage.FileChooser;
import skadistats.clarity.analyzer.Analyzer;
import skadistats.clarity.analyzer.replay.ReplayController;
import skadistats.clarity.analyzer.replay.TickLogIndex;
import skadistats.clarity.analyzer.util.FXResources;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

import static javafx.beans.binding.Bindings.createBooleanBinding;

public class MainView implements Initializable {

    @FXML
    public GridPane rootPane;

    @FXML
    public TabPane tabPane;

    @FXML
    public Button buttonPlay;

    @FXML
    public Slider slider;

    @FXML
    public TickCounter tickCounter;

    @FXML
    public Label labelLastTick;

    @FXML
    private Tab entitiesTab;

    @FXML
    private EntitiesView entitiesViewController;

    @FXML
    private StringTablesView stringTablesViewController;

    private Preferences preferences;

    private ReplayController replayController;
    private final List<Tab> logTabs = new ArrayList<>();

    public void initialize(java.net.URL location, java.util.ResourceBundle resources) {
        preferences = Preferences.userNodeForPackage(this.getClass());
        replayController = new ReplayController(slider);

        var runnerIsNull = createBooleanBinding(() -> replayController.getRunner() == null, replayController.runnerProperty());
        buttonPlay.disableProperty().bind(runnerIsNull);
        buttonPlay.textProperty().bind(EasyBind.map(replayController.playingProperty(), playing -> playing ? "⏸" : "⏵"));
        slider.disableProperty().bind(runnerIsNull);

        tickCounter.disableProperty().bind(runnerIsNull.or(replayController.tickProperty().lessThan(0)));
        tickCounter.init(replayController, rootPane::requestFocus);
        labelLastTick.textProperty().bind(replayController.lastTickProperty().asString());

        entitiesViewController.init(replayController);
        stringTablesViewController.init(replayController);
        addTickLogTab(replayController.combatLogProperty());
        addTickLogTab(replayController.gameEventsProperty());

        rootPane.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getTarget() instanceof TextField) return;
            if (e.getCode() == KeyCode.SPACE) {
                if (!buttonPlay.isDisabled()) replayController.setPlaying(!replayController.isPlaying());
                e.consume();
            } else if (entitiesTab.isSelected() && entitiesViewController.handleNavigationKey(e.getCode())) {
                e.consume();
            }
        });
    }

    private void addTickLogTab(ReadOnlyObjectProperty<TickLogIndex> indexProperty) {
        try {
            var loader = new FXMLLoader(FXResources.getResource("ticklog.fxml"));
            var content = loader.<Node>load();
            var tab = new Tab(null, content);
            loader.<TickLogView>getController().init(replayController, indexProperty, tab.selectedProperty());
            logTabs.add(tab);
            var order = logTabs.size() - 1;
            indexProperty.addListener((v, o, n) -> {
                if (n == null) {
                    tabPane.getTabs().remove(tab);
                } else {
                    tab.setText(n.getKind().title());
                    if (!tabPane.getTabs().contains(tab)) {
                        var position = (int) tabPane.getTabs().stream()
                                .filter(t -> !logTabs.contains(t) || logTabs.indexOf(t) < order)
                                .count();
                        tabPane.getTabs().add(position, tab);
                    }
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
        tabPane.getSelectionModel().select(entitiesTab);
        replayController.load(replayFile);
    }

    public void clickPlay(ActionEvent actionEvent) {
        replayController.setPlaying(!replayController.isPlaying());
    }

}
