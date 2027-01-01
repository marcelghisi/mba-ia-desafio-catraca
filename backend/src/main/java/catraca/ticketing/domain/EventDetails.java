package catraca.ticketing.domain;

import static catraca.shared.FieldError.Code.BELOW_OCCUPIED;
import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.NOT_IN_FUTURE;
import static catraca.shared.FieldError.Code.REQUIRED;
import static catraca.shared.FieldError.Code.TOO_LARGE;
import static catraca.shared.FieldError.Code.TOO_LONG;
import static catraca.shared.FieldError.Code.TOO_SMALL;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

import catraca.shared.InvalidFields;
import catraca.shared.Text;
import catraca.shared.Validation;

/**
 * What the organizer fills in. What a person sends goes through {@link #of}; the constructor is for what is already
 * stored, whose date may be in the past by now.
 */
public record EventDetails(String name, Instant startsAt, String venue, int capacity, long priceCents) {

    /** Every date in the product is read and shown in this time zone. */
    public static final ZoneId TIME_ZONE = ZoneId.of("America/Sao_Paulo");

    private static final int MAX_TEXT_LENGTH = 200;
    private static final int MAX_CAPACITY = 1_000_000;
    private static final int MAX_PRICE_CENTS = 100_000_000;
    private static final int START_LENGTH = "2027-02-06T14:00".length();
    private static final DateTimeFormatter START_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm").withResolverStyle(ResolverStyle.STRICT);

    /** Values as they came, of any type, so that 2.5 or a text in place of an integer is refused, not converted. */
    public record Input(Object name, Object startsAt, Object venue, Object capacity, Object priceCents) {
    }

    /** @throws InvalidFields with every invalid field */
    public static EventDetails of(Input input, int occupiedSeats, Instant now) {
        Validation validation = new Validation();
        String name = validation.collect(() -> text("name", input.name()));
        Instant startsAt = validation.collect(() -> start(input.startsAt(), now));
        String venue = validation.collect(() -> text("venue", input.venue()));
        Integer capacity = validation.collect(() -> capacity(input.capacity(), occupiedSeats));
        Integer priceCents = validation.collect(() -> positiveInteger("priceCents", input.priceCents(), MAX_PRICE_CENTS));
        validation.throwIfInvalid();
        return new EventDetails(name, startsAt, venue, capacity, priceCents);
    }

    private static String text(String field, Object raw) {
        String value = requiredText(field, raw).strip();
        if (Text.length(value) > MAX_TEXT_LENGTH) {
            throw new InvalidFields(field, TOO_LONG);
        }
        if (!Text.isStorable(value)) {
            throw new InvalidFields(field, MALFORMED);
        }
        return value;
    }

    private static Instant start(Object raw, Instant now) {
        String value = requiredText("startsAt", raw);
        // The pattern alone would also take years with more than four digits.
        if (value.length() != START_LENGTH) {
            throw new InvalidFields("startsAt", MALFORMED);
        }
        Instant start;
        try {
            start = LocalDateTime.parse(value, START_FORMAT).atZone(TIME_ZONE).toInstant();
        } catch (DateTimeParseException invalid) {
            throw new InvalidFields("startsAt", MALFORMED);
        }
        if (!start.isAfter(now)) {
            throw new InvalidFields("startsAt", NOT_IN_FUTURE);
        }
        return start;
    }

    private static int capacity(Object raw, int occupiedSeats) {
        int value = positiveInteger("capacity", raw, MAX_CAPACITY);
        if (value < occupiedSeats) {
            throw new InvalidFields("capacity", BELOW_OCCUPIED);
        }
        return value;
    }

    private static String requiredText(String field, Object raw) {
        requireValue(field, raw);
        if (!(raw instanceof String value)) {
            throw new InvalidFields(field, MALFORMED);
        }
        return value;
    }

    private static int positiveInteger(String field, Object raw, int max) {
        requireValue(field, raw);
        if (!(raw instanceof Integer || raw instanceof Long || raw instanceof BigInteger)) {
            throw new InvalidFields(field, MALFORMED);
        }
        BigInteger value = new BigInteger(raw.toString());
        if (value.signum() <= 0) {
            throw new InvalidFields(field, TOO_SMALL);
        }
        if (value.compareTo(BigInteger.valueOf(max)) > 0) {
            throw new InvalidFields(field, TOO_LARGE);
        }
        return value.intValueExact();
    }

    private static void requireValue(String field, Object raw) {
        if (raw == null || raw instanceof String text && text.isBlank()) {
            throw new InvalidFields(field, REQUIRED);
        }
    }
}
