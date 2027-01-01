package catraca.shared;

import java.nio.charset.StandardCharsets;

public final class Text {

    private Text() {
    }

    /** False for the NUL character and for broken surrogate pairs, which the database refuses. */
    public static boolean isStorable(String value) {
        return value.indexOf('\0') < 0 && StandardCharsets.UTF_8.newEncoder().canEncode(value);
    }

    /** Length in characters as the database counts them, so that an emoji is one. */
    public static int length(String value) {
        return value.codePointCount(0, value.length());
    }
}
