package skadistats.clarity.analyzer.replay;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import skadistats.clarity.processor.runner.SimpleRunner;
import skadistats.clarity.source.LiveSource;
import skadistats.clarity.source.Source;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

public class TickLogIndex {

    public record Kind(
            String title,
            String filterPrompt,
            String timeTitle,
            String categoryTitle,
            Predicate<String> selectedByDefault,
            Comparator<String> categoryOrder
    ) {
        public Comparator<String> categoryOrderOrNatural() {
            return categoryOrder != null ? categoryOrder : Comparator.naturalOrder();
        }
    }

    private static final Logger log = LoggerFactory.getLogger(TickLogIndex.class);

    private final Kind kind;
    private final Function<Consumer<TickLogRow>, Object> collectorFactory;
    private final Consumer<Runnable> uiExecutor;
    private final ObservableList<TickLogRow> rows = FXCollections.observableArrayList();
    private final ObservableList<TickLogRow> rowsView = FXCollections.unmodifiableObservableList(rows);
    private final Object lock = new Object();
    private List<TickLogRow> pending = new ArrayList<>();
    private boolean drainScheduled;
    private volatile LiveSource liveSource;
    private volatile boolean stopped;

    public TickLogIndex(Kind kind, Function<Consumer<TickLogRow>, Object> collectorFactory) {
        this(kind, collectorFactory, Platform::runLater);
    }

    public TickLogIndex(Kind kind, Function<Consumer<TickLogRow>, Object> collectorFactory, Consumer<Runnable> uiExecutor) {
        this.kind = kind;
        this.collectorFactory = collectorFactory;
        this.uiExecutor = uiExecutor;
    }

    public Kind getKind() {
        return kind;
    }

    public ObservableList<TickLogRow> getRows() {
        return rowsView;
    }

    public static int firstAfter(List<? extends TickLogRow> rows, int tick) {
        var lo = 0;
        var hi = rows.size();
        while (lo < hi) {
            var mid = (lo + hi) >>> 1;
            if (rows.get(mid).tick() > tick) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        return lo;
    }

    public void run(Source source) throws Exception {
        new SimpleRunner(source).runWith(collectorFactory.apply(this::add));
    }

    public void start(File file, long timeout, TimeUnit timeUnit) {
        var source = new LiveSource(file.getAbsoluteFile().toString(), timeout, timeUnit);
        liveSource = source;
        var thread = new Thread(() -> {
            try {
                run(source);
            } catch (Exception e) {
                if (!stopped) {
                    log.warn("{} index aborted", kind.title(), e);
                }
            } finally {
                try {
                    source.close();
                } catch (Exception ignored) {
                }
            }
        }, "tick-log-index-" + kind.title());
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        stopped = true;
        var source = liveSource;
        if (source != null) {
            source.stop();
        }
    }

    private void add(TickLogRow row) {
        synchronized (lock) {
            pending.add(row);
            if (drainScheduled) return;
            drainScheduled = true;
        }
        uiExecutor.accept(this::drain);
    }

    private void drain() {
        List<TickLogRow> batch;
        synchronized (lock) {
            batch = pending;
            pending = new ArrayList<>();
            drainScheduled = false;
        }
        rows.addAll(batch);
    }

}
