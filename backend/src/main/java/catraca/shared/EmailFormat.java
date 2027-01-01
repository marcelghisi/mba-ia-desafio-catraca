package catraca.shared;

import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.REQUIRED;
import static catraca.shared.FieldError.Code.TOO_LONG;

import java.util.Locale;
import java.util.regex.Pattern;

/** The only rule of what an e-mail is, for whoever has an account and for whoever does not. */
public final class EmailFormat {

    private static final int MAX_LENGTH = 254;
    private static final Pattern FORMAT = Pattern.compile(
            "[^\\s\\p{Cntrl}@]+@[^\\s\\p{Cntrl}@.]+(\\.[^\\s\\p{Cntrl}@.]+)+", Pattern.UNICODE_CHARACTER_CLASS);

    private EmailFormat() {
    }

    /**
     * @param field name to point at when the e-mail is refused
     * @return the e-mail trimmed and in lower case
     */
    public static String normalize(String field, String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidFields(field, REQUIRED);
        }
        String email = raw.strip().toLowerCase(Locale.ROOT);
        if (Text.length(email) > MAX_LENGTH) {
            throw new InvalidFields(field, TOO_LONG);
        }
        if (!FORMAT.matcher(email).matches() || !Text.isStorable(email)) {
            throw new InvalidFields(field, MALFORMED);
        }
        return email;
    }
}
