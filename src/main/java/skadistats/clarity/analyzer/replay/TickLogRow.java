package skadistats.clarity.analyzer.replay;

public interface TickLogRow {

    int tick();

    String time();

    String category();

    String text();

    boolean matches(String lowerCaseText);

}
