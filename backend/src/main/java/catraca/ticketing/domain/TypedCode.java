package catraca.ticketing.domain;

import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.REQUIRED;

import java.util.Locale;

import catraca.shared.InvalidFields;
import catraca.shared.Text;

/** A ticket code as someone typed it. It may not exist, and it never shows itself as text, because it lets people in. */
public record TypedCode(String value) {

    /** @param raw value as it came, of any type, so that a JSON number is refused, not converted */
    public static TypedCode of(Object raw) {
        if (raw == null || raw instanceof String text && text.isBlank()) {
            throw new InvalidFields("code", REQUIRED);
        }
        if (!(raw instanceof String typed)) {
            throw new InvalidFields("code", MALFORMED);
        }
        return new TypedCode(typed.strip().toUpperCase(Locale.ROOT));
    }

    /** False for text that the database refuses, and so no ticket has it. */
    public boolean mayExist() {
        return Text.isStorable(value);
    }

    @Override
    public String toString() {
        return "TypedCode[hidden]";
    }
}
