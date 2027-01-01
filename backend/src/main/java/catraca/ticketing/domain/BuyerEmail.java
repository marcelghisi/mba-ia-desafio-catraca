package catraca.ticketing.domain;

import static catraca.shared.FieldError.Code.MALFORMED;

import catraca.shared.EmailFormat;
import catraca.shared.InvalidFields;

/** All that is known of who bought from a partner. Never shows itself as text, so that it cannot end up in a log. */
public record BuyerEmail(String value) {

    public BuyerEmail {
        value = EmailFormat.normalize("buyerEmail", value);
    }

    /** @param raw value as it came, of any type, so that a JSON number is refused, not converted */
    public static BuyerEmail of(Object raw) {
        if (raw != null && !(raw instanceof String)) {
            throw new InvalidFields("buyerEmail", MALFORMED);
        }
        return new BuyerEmail((String) raw);
    }

    @Override
    public String toString() {
        return "BuyerEmail[hidden]";
    }
}
