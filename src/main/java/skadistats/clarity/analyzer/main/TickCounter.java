package skadistats.clarity.analyzer.main;

import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import skadistats.clarity.analyzer.replay.ReplayController;

public class TickCounter extends StackPane {

    private static final int MAX_DIGITS = 9;

    private final Label label = new Label();
    private final TextField field = new TextField();

    private ReplayController replayController;
    private Runnable releaseFocus;

    public TickCounter() {
        label.setCursor(Cursor.HAND);
        label.setTooltip(new Tooltip("Click to go to a tick"));
        label.setOnMouseClicked(e -> startEditing());
        label.visibleProperty().bind(field.visibleProperty().not());
        label.managedProperty().bind(label.visibleProperty());

        field.setAlignment(Pos.CENTER_RIGHT);
        field.setPrefColumnCount(6);
        field.setTextFormatter(new TextFormatter<>(change ->
                change.getControlNewText().matches("\\d{0," + MAX_DIGITS + "}") ? change : null));
        field.setVisible(false);
        field.managedProperty().bind(field.visibleProperty());
        field.focusedProperty().addListener((v, o, focused) -> field.setVisible(focused));
        field.setOnAction(e -> {
            goToEnteredTick();
            releaseFocus.run();
        });
        field.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                releaseFocus.run();
                e.consume();
            }
        });

        getChildren().addAll(label, field);
    }

    public void init(ReplayController replayController, Runnable releaseFocus) {
        this.replayController = replayController;
        this.releaseFocus = releaseFocus;
        label.textProperty().bind(replayController.tickProperty().asString());
    }

    private void startEditing() {
        field.setText(label.getText());
        field.setVisible(true);
        field.requestFocus();
        field.selectAll();
    }

    private void goToEnteredTick() {
        if (!field.getText().isEmpty()) {
            replayController.seekTo(Math.min(Integer.parseInt(field.getText()), replayController.lastTickProperty().get()));
        }
    }

}
