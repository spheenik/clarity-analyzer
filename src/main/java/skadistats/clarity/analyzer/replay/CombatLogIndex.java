package skadistats.clarity.analyzer.replay;

import skadistats.clarity.event.Insert;
import skadistats.clarity.model.CombatLogEntry;
import skadistats.clarity.model.EngineId;
import skadistats.clarity.processor.gameevents.OnCombatLogEntry;
import skadistats.clarity.processor.runner.Context;
import skadistats.clarity.wire.dota.common.proto.DOTACombatLog.DOTA_COMBATLOG_TYPES;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class CombatLogIndex {

    public static final TickLogIndex.Kind KIND = new TickLogIndex.Kind(
            "Combat Log",
            "Filter by unit, ability or item...",
            "time",
            "type",
            Set.of("DAMAGE", "HEAL", "MODIFIER_ADD", "MODIFIER_REMOVE", "DEATH", "ABILITY", "ITEM")::contains,
            Comparator.comparingInt(CombatLogIndex::typeOrdinal).thenComparing(Comparator.naturalOrder())
    );

    private static final Map<String, Integer> TYPE_ORDINALS = typeOrdinals();

    private CombatLogIndex() {
    }

    private static Map<String, Integer> typeOrdinals() {
        var ordinals = new HashMap<String, Integer>();
        for (var type : DOTA_COMBATLOG_TYPES.values()) {
            ordinals.put(CombatLogRow.shortTypeName(type), type.ordinal());
        }
        return ordinals;
    }

    private static int typeOrdinal(String category) {
        return TYPE_ORDINALS.getOrDefault(category, Integer.MAX_VALUE);
    }

    public static boolean isSupported(EngineId engineId) {
        return engineId == EngineId.DOTA_S1 || engineId == EngineId.DOTA_S2;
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

        @OnCombatLogEntry
        protected void onCombatLogEntry(CombatLogEntry cle) {
            sink.accept(CombatLogRow.of(context.getTick(), cle));
        }

    }

}
