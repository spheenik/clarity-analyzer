package skadistats.clarity.analyzer.replay;

import skadistats.clarity.model.CombatLogEntry;

import static java.lang.String.format;

public final class CombatLogFormatter {

    private static final String[] NAME_PREFIXES = {"npc_dota_hero_", "npc_dota_"};

    private CombatLogFormatter() {
    }

    public static String shortName(String name) {
        if (name == null) return null;
        for (var prefix : NAME_PREFIXES) {
            if (name.startsWith(prefix)) return name.substring(prefix.length());
        }
        return name;
    }

    public static String gameTime(float seconds) {
        var millis = (long) (1000.0f * Math.abs(seconds));
        return format("%s%d:%02d.%03d", seconds < 0 ? "-" : "", millis / 60000, millis / 1000 % 60, millis % 1000);
    }

    public static String attacker(CombatLogEntry cle) {
        return compile(cle.getAttackerName(), cle.isAttackerIllusion());
    }

    public static String target(CombatLogEntry cle) {
        return compile(cle.getTargetName(), cle.isTargetIllusion());
    }

    public static String inflictor(CombatLogEntry cle) {
        return shortName(cle.getInflictorName());
    }

    private static String compile(String name, boolean isIllusion) {
        return name != null ? shortName(name) + (isIllusion ? " (Illusion)" : "") : "UNKNOWN";
    }

    private static String with(String inflictor) {
        return inflictor != null ? " with " + inflictor : "";
    }

    private static String on(CombatLogEntry cle, String preposition) {
        return cle.getTargetName() != null ? " " + preposition + " " + target(cle) : "";
    }

    public static String describe(CombatLogEntry cle) {
        var inflictor = inflictor(cle);
        return switch (cle.getType()) {
            case DOTA_COMBATLOG_DAMAGE -> format("%s hits %s%s for %d damage%s",
                    attacker(cle), target(cle), with(inflictor), cle.getValue(),
                    cle.getHealth() != 0 ? format(" (%d->%d)", cle.getHealth() + cle.getValue(), cle.getHealth()) : "");
            case DOTA_COMBATLOG_HEAL -> format("%s's %s heals %s for %d health (%d->%d)",
                    attacker(cle), inflictor, target(cle), cle.getValue(), cle.getHealth() - cle.getValue(), cle.getHealth());
            case DOTA_COMBATLOG_MODIFIER_ADD -> format("%s receives %s buff/debuff from %s",
                    target(cle), inflictor, attacker(cle));
            case DOTA_COMBATLOG_MODIFIER_REMOVE -> format("%s loses %s buff/debuff", target(cle), inflictor);
            case DOTA_COMBATLOG_DEATH -> format("%s is killed by %s", target(cle), attacker(cle));
            case DOTA_COMBATLOG_ABILITY -> format("%s %s ability %s (lvl %d)%s%s",
                    attacker(cle), cle.isAbilityToggleOn() || cle.isAbilityToggleOff() ? "toggles" : "casts",
                    inflictor, cle.getAbilityLevel(),
                    cle.isAbilityToggleOn() ? " on" : cle.isAbilityToggleOff() ? " off" : "", on(cle, "on"));
            case DOTA_COMBATLOG_ITEM -> format("%s uses %s%s", attacker(cle), inflictor, on(cle, "on"));
            case DOTA_COMBATLOG_LOCATION -> format("%s location (%s, %s)",
                    target(cle), cle.getLocationX(), cle.getLocationY());
            case DOTA_COMBATLOG_GOLD -> format("%s %s %d gold (reason: %d)",
                    target(cle), cle.getValue() < 0 ? "loses" : "receives", Math.abs(cle.getValue()), cle.getGoldReason());
            case DOTA_COMBATLOG_GAME_STATE -> format("game state is now %d", cle.getValue());
            case DOTA_COMBATLOG_XP -> format("%s gains %d XP (reason: %d)", target(cle), cle.getValue(), cle.getXpReason());
            case DOTA_COMBATLOG_PURCHASE -> format("%s purchases %s", target(cle), cle.getValueName());
            case DOTA_COMBATLOG_BUYBACK -> format("player in slot %d buys back", cle.getValue());
            case DOTA_COMBATLOG_ABILITY_TRIGGER -> format("%s has ability %s triggered%s",
                    attacker(cle), inflictor, on(cle, "by"));
            case DOTA_COMBATLOG_PLAYERSTATS -> format("%s last_hits: %d networth: %d wards: %d",
                    target(cle), cle.getLastHits(), cle.getNetworth(), cle.getObsWardsPlaced());
            case DOTA_COMBATLOG_MULTIKILL -> format("%s MULTI KILL (x%d)", target(cle), cle.getValue());
            case DOTA_COMBATLOG_KILLSTREAK -> format("%s is on a %d kill streak", target(cle), cle.getValue());
            case DOTA_COMBATLOG_TEAM_BUILDING_KILL -> format("building %s is destroyed (attacker team: %d, target team: %d)",
                    target(cle), cle.getAttackerTeam(), cle.getTargetTeam());
            case DOTA_COMBATLOG_FIRST_BLOOD -> format("FIRST BLOOD (team: %d, assists: %s)",
                    cle.getAttackerTeam(), cle.getAssistPlayers());
            case DOTA_COMBATLOG_MODIFIER_STACK_EVENT -> format("%s %s modifier %s stack count: %d",
                    target(cle), inflictor,
                    cle.hasModifierDuration() ? format("(duration: %.1fs)", cle.getModifierDuration()) : "",
                    cle.getStackCount());
            case DOTA_COMBATLOG_NEUTRAL_CAMP_STACK -> format("%s stacks a neutral camp (type: %d, team: %d)",
                    attacker(cle), cle.getNeutralCampType(), cle.getNeutralCampTeam());
            case DOTA_COMBATLOG_PICKUP_RUNE -> format("%s picks up rune (type: %d)", target(cle), cle.getRuneType());
            case DOTA_COMBATLOG_REVEALED_INVISIBLE -> format("%s is revealed (invisible)", target(cle));
            case DOTA_COMBATLOG_HERO_SAVED -> format("%s saves %s", attacker(cle), target(cle));
            case DOTA_COMBATLOG_MANA_RESTORED -> format("%s's %s restores %d mana to %s",
                    attacker(cle), inflictor, cle.getValue(), target(cle));
            case DOTA_COMBATLOG_HERO_LEVELUP -> format("%s reaches level %d", target(cle), cle.getValue());
            case DOTA_COMBATLOG_BOTTLE_HEAL_ALLY -> format("%s bottle heals %s", attacker(cle), target(cle));
            case DOTA_COMBATLOG_ENDGAME_STATS -> format("endgame stats for %s", target(cle));
            case DOTA_COMBATLOG_INTERRUPT_CHANNEL -> format("%s interrupts %s's channel", attacker(cle), target(cle));
            case DOTA_COMBATLOG_ALLIED_GOLD -> format("%s receives %d allied gold", target(cle), cle.getValue());
            case DOTA_COMBATLOG_AEGIS_TAKEN -> format("%s picks up the Aegis", target(cle));
            case DOTA_COMBATLOG_MANA_DAMAGE -> format("%s burns %d mana from %s%s",
                    attacker(cle), cle.getValue(), target(cle), with(inflictor));
            case DOTA_COMBATLOG_PHYSICAL_DAMAGE_PREVENTED -> format("%s prevents %d physical damage to %s",
                    attacker(cle), cle.getValue(), target(cle));
            case DOTA_COMBATLOG_UNIT_SUMMONED -> format("%s summons %s", attacker(cle), target(cle));
            case DOTA_COMBATLOG_ATTACK_EVADE -> format("%s evades attack from %s", target(cle), attacker(cle));
            case DOTA_COMBATLOG_TREE_CUT -> format("%s cuts a tree at (%s, %s)",
                    attacker(cle), cle.getLocationX(), cle.getLocationY());
            case DOTA_COMBATLOG_SUCCESSFUL_SCAN -> format("successful scan (team: %d)", cle.getAttackerTeam());
            case DOTA_COMBATLOG_END_KILLSTREAK -> format("%s's kill streak of %d is ended by %s",
                    target(cle), cle.getValue(), attacker(cle));
            case DOTA_COMBATLOG_BLOODSTONE_CHARGE -> format("%s bloodstone charge count: %d", target(cle), cle.getValue());
            case DOTA_COMBATLOG_CRITICAL_DAMAGE -> format("%s crits %s for %d damage%s",
                    attacker(cle), target(cle), cle.getValue(), with(inflictor));
            case DOTA_COMBATLOG_SPELL_ABSORB -> format("%s absorbs spell %s from %s", target(cle), inflictor, attacker(cle));
            case DOTA_COMBATLOG_UNIT_TELEPORTED -> format("%s teleports", target(cle));
            case DOTA_COMBATLOG_KILL_EATER_EVENT -> format("%s kill eater event (id: %d)", target(cle), cle.getKillEaterEvent());
            case DOTA_COMBATLOG_NEUTRAL_ITEM_EARNED -> format("%s earns a neutral item", target(cle));
            case DOTA_COMBATLOG_STAT_TRACKER_PLAYER -> format("%s stat tracker (id: %d)", target(cle), cle.getTrackedStatId());
            case null, default -> format("(%d) %s", cle.getTypeId(), cle);
        };
    }

}
