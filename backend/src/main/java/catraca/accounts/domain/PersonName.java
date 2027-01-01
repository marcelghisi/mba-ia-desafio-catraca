package catraca.accounts.domain;

import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.REQUIRED;
import static catraca.shared.FieldError.Code.TOO_LONG;

import catraca.shared.InvalidFields;
import catraca.shared.Text;

public record PersonName(String value) {

    private static final int MAX_LENGTH = 200;

    public PersonName {
        if (value == null || value.isBlank()) {
            throw new InvalidFields("name", REQUIRED);
        }
        value = value.strip();
        if (Text.length(value) > MAX_LENGTH) {
            throw new InvalidFields("name", TOO_LONG);
        }
        if (!Text.isStorable(value)) {
            throw new InvalidFields("name", MALFORMED);
        }
    }

    public static PersonName of(String raw) {
        return new PersonName(raw);
    }
}
