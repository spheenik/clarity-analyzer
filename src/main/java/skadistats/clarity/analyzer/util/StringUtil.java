package skadistats.clarity.analyzer.util;

public class StringUtil {

    public static boolean containsIgnoreCase(String value, String text) {
        for (var i = value.length() - text.length(); i >= 0; i--) {
            if (value.regionMatches(true, i, text, 0, text.length())) {
                return true;
            }
        }
        return false;
    }

}
