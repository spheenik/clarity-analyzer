package skadistats.clarity.analyzer.replay;

import javafx.application.Platform;
import skadistats.clarity.analyzer.util.PendingActionList;
import skadistats.clarity.processor.reader.OnTickEnd;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UiBatch {

    private final PendingActionList pendingActions;
    private final List<Runnable> beginHooks = new ArrayList<>();
    private final List<Runnable> endHooks = new ArrayList<>();

    public UiBatch() {
        this(Platform::runLater);
    }

    public UiBatch(Consumer<Runnable> uiExecutor) {
        this.pendingActions = new PendingActionList("uiBatch", uiExecutor);
    }

    public void add(Runnable action) {
        pendingActions.add(action);
    }

    public void addHooks(Runnable begin, Runnable end) {
        beginHooks.add(begin);
        endHooks.add(end);
    }

    @OnTickEnd
    protected void onTickEnd(boolean synthetic) {
        pendingActions.schedule(() -> beginHooks.forEach(Runnable::run), () -> endHooks.forEach(Runnable::run));
    }

}
