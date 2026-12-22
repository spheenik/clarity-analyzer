package skadistats.clarity.analyzer.replay;

import skadistats.clarity.model.CombatLogEntry;
import skadistats.clarity.wire.dota.common.proto.DOTACombatLog.DOTA_COMBATLOG_TYPES;

import java.util.Locale;

public record CombatLogRow(
        int tick,
        String category,
        float timestamp,
        String attacker,
        String target,
        String inflictor,
        String damageSource,
        String text
) implements TickLogRow {

    static final String TYPE_PREFIX = "DOTA_COMBATLOG_";

    public static CombatLogRow of(int tick, CombatLogEntry cle) {
        return new CombatLogRow(
                tick,
                categoryOf(cle),
                cle.getTimestamp(),
                CombatLogFormatter.shortName(cle.getAttackerName()),
                CombatLogFormatter.shortName(cle.getTargetName()),
                CombatLogFormatter.shortName(cle.getInflictorName()),
                CombatLogFormatter.shortName(cle.getDamageSourceName()),
                CombatLogFormatter.describe(cle)
        );
    }

    private static String categoryOf(CombatLogEntry cle) {
        var type = cle.getType();
        return type != null ? shortTypeName(type) : "UNKNOWN_" + cle.getTypeId();
    }

    static String shortTypeName(DOTA_COMBATLOG_TYPES type) {
        var name = type.name();
        return name.startsWith(TYPE_PREFIX) ? name.substring(TYPE_PREFIX.length()) : name;
    }

    @Override
    public String time() {
        return CombatLogFormatter.gameTime(timestamp);
    }

    @Override
    public boolean matches(String lowerCaseText) {
        return contains(attacker, lowerCaseText)
                || contains(target, lowerCaseText)
                || contains(inflictor, lowerCaseText)
                || contains(damageSource, lowerCaseText);
    }

    private static boolean contains(String name, String lowerCaseText) {
        return name != null && name.toLowerCase(Locale.ROOT).contains(lowerCaseText);
    }

}
