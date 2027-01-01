package catraca.ticketing.domain;

import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.REQUIRED;

import java.util.regex.Pattern;

import catraca.shared.InvalidFields;

/** Goes only to the gateway: it is never stored and never shows itself as text, so that it cannot end up in a log. */
public record CardNumber(String digits) {

    private static final Pattern SIXTEEN_DIGITS = Pattern.compile("[0-9]{16}");

    public CardNumber {
        if (!SIXTEEN_DIGITS.matcher(digits).matches()) {
            throw new InvalidFields("cardNumber", MALFORMED);
        }
    }

    /** @param raw value as it came, of any type, so that a JSON number is refused, not converted */
    public static CardNumber of(Object raw) {
        if (raw == null || raw instanceof String text && text.isBlank()) {
            throw new InvalidFields("cardNumber", REQUIRED);
        }
        if (!(raw instanceof String digits)) {
            throw new InvalidFields("cardNumber", MALFORMED);
        }
        return new CardNumber(digits);
    }

    public String lastFour() {
        return digits.substring(digits.length() - 4);
    }

    @Override
    public String toString() {
        return "CardNumber[hidden]";
    }
}
