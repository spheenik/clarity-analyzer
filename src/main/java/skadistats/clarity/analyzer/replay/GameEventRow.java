package skadistats.clarity.analyzer.replay;

import skadistats.clarity.model.GameEvent;

import java.util.Locale;

public record GameEventRow(
        int tick,
        String name,
        String text
) implements TickLogRow {

    public static GameEventRow of(int tick, GameEvent event) {
        var keys = event.getDescriptor().getKeys();
        var sb = new StringBuilder();
        for (var i = 0; i < keys.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(keys[i]).append('=').append((Object) event.getProperty(i));
        }
        return new GameEventRow(tick, event.getName(), sb.toString());
    }

    @Override
    public String time() {
        return Integer.toString(tick);
    }

    @Override
    public String category() {
        return name;
    }

    @Override
    public boolean matches(String lowerCaseText) {
        return text.toLowerCase(Locale.ROOT).contains(lowerCaseText)
                || name.toLowerCase(Locale.ROOT).contains(lowerCaseText);
    }

}
