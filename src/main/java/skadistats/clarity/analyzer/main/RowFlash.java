package skadistats.clarity.analyzer.main;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.scene.control.TableRow;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.function.Supplier;

class RowFlash {

    private static final Duration DURATION = Duration.millis(500);

    private final Supplier<TableRow<?>> row;
    private final Animation animation = new Transition() {
        {
            setCycleDuration(DURATION);
            setInterpolator(Interpolator.EASE_OUT);
        }

        @Override
        protected void interpolate(double frac) {
            var col = Color.YELLOW.interpolate(Color.WHITE, frac);
            setStyle(String.format(
                    "-fx-control-inner-background: #%02X%02X%02X;",
                    (int) (col.getRed() * 255),
                    (int) (col.getGreen() * 255),
                    (int) (col.getBlue() * 255)
            ));
        }
    };

    RowFlash(Supplier<TableRow<?>> row) {
        this.row = row;
    }

    void playFrom(long changedAtMillis) {
        animation.stop();
        var elapsed = System.currentTimeMillis() - changedAtMillis;
        if (elapsed < DURATION.toMillis()) {
            animation.playFrom(Duration.millis(elapsed));
        } else {
            setStyle("");
        }
    }

    void clear() {
        animation.stop();
        setStyle("");
    }

    private void setStyle(String style) {
        var r = row.get();
        if (r != null) {
            r.setStyle(style);
        }
    }

}
