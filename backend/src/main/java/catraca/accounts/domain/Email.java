package catraca.accounts.domain;

import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.REQUIRED;
import static catraca.shared.FieldError.Code.TOO_LONG;

import java.util.Locale;
import java.util.regex.Pattern;

import catraca.shared.InvalidFields;
import catraca.shared.Text;

/** Login e-mail, always trimmed and in lower case, so that two spellings are the same account. */
public record Email(String value) {

    private static final int MAX_LENGTH = 254;
    private static final Pattern FORMAT = Pattern.compile(
            "[^\\s\\p{Cntrl}@]+@[^\\s\\p{Cntrl}@.]+(\\.[^\\s\\p{Cntrl}@.]+)+", Pattern.UNICODE_CHARACTER_CLASS);

    public Email {
        if (value == null || value.isBlank()) {
            throw new InvalidFields("email", REQUIRED);
        }
        value = value.strip().toLowerCase(Locale.ROOT);
        if (Text.length(value) > MAX_LENGTH) {
            throw new InvalidFields("email", TOO_LONG);
        }
        if (!FORMAT.matcher(value).matches() || !Text.isStorable(value)) {
            throw new InvalidFields("email", MALFORMED);
        }
    }

    public static Email of(String raw) {
        return new Email(raw);
    }
}
