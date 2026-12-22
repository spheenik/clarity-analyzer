package skadistats.clarity.analyzer.replay;

import skadistats.clarity.event.Insert;
import skadistats.clarity.model.GameEvent;
import skadistats.clarity.processor.gameevents.CombatLog;
import skadistats.clarity.processor.gameevents.OnGameEvent;
import skadistats.clarity.processor.runner.Context;

import java.util.function.Consumer;

public final class GameEventIndex {

    public static final TickLogIndex.Kind KIND = new TickLogIndex.Kind(
            "Game Events",
            "Filter by key or value...",
            "tick",
            "event",
            name -> true,
            null
    );

    private GameEventIndex() {
    }

    public static TickLogIndex create() {
        return new TickLogIndex(KIND, Collector::new);
    }

    public static TickLogIndex create(Consumer<Runnable> uiExecutor) {
        return new TickLogIndex(KIND, Collector::new, uiExecutor);
    }

    public static class Collector {

        private final Consumer<TickLogRow> sink;

        @Insert
        private Context context;

        Collector(Consumer<TickLogRow> sink) {
            this.sink = sink;
        }

        @OnGameEvent
        protected void onGameEvent(GameEvent event) {
            if (CombatLog.GAME_EVENT_NAME.equals(event.getName())) return;
            sink.accept(GameEventRow.of(context.getTick(), event));
        }

    }

}
