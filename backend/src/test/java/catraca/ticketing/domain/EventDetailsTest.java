package catraca.ticketing.domain;

import static catraca.shared.FieldError.Code.BELOW_OCCUPIED;
import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.NOT_IN_FUTURE;
import static catraca.shared.FieldError.Code.REQUIRED;
import static catraca.shared.FieldError.Code.TOO_LARGE;
import static catraca.shared.FieldError.Code.TOO_LONG;
import static catraca.shared.FieldError.Code.TOO_SMALL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import catraca.shared.FieldError;
import catraca.shared.InvalidFields;
import catraca.ticketing.domain.EventDetails.Input;

class EventDetailsTest {

    /** 11:00 in São Paulo. */
    private static final Instant NOW = Instant.parse("2027-01-01T14:00:00Z");

    @Test
    void keepsValidFields() {
        EventDetails details = EventDetails.of(
                new Input("  Show no bar ", "2027-02-12T20:00", " Bar da Esquina ", 10, 15000), 0, NOW);

        assertThat(details).isEqualTo(new EventDetails("Show no bar", Instant.parse("2027-02-12T23:00:00Z"),
                "Bar da Esquina", 10, 15000));
    }

    @Test
    void startMustBeAfterNow() {
        assertThat(errorsOf("startsAt", "2027-01-01T10:59")).containsExactly(error("startsAt", NOT_IN_FUTURE));
        assertThat(errorsOf("startsAt", "2027-01-01T11:00")).containsExactly(error("startsAt", NOT_IN_FUTURE));
        assertThat(errorsOf("startsAt", "2027-01-01T11:01")).isEmpty();
    }

    @Test
    void startIsReadInSaoPauloTime() {
        EventDetails details = EventDetails.of(with("startsAt", "2027-02-06T14:00"), 0, NOW);

        assertThat(details.startsAt()).isEqualTo(Instant.parse("2027-02-06T17:00:00Z"));
    }

    @Test
    void rejectsInvalidFields() {
        for (String text : List.of("name", "venue")) {
            assertRejected(text, null, REQUIRED);
            assertRejected(text, "", REQUIRED);
            assertRejected(text, "  ", REQUIRED);
            assertRejected(text, "a".repeat(201), TOO_LONG);
            assertRejected(text, "a\0b", MALFORMED);
            assertRejected(text, 12, MALFORMED);
            assertThat(errorsOf(text, "😀".repeat(200))).isEmpty();
        }

        assertRejected("startsAt", null, REQUIRED);
        assertRejected("startsAt", " ", REQUIRED);
        for (Object date : List.of("amanhã", "2027-02-30T10:00", "2027-02-06T24:00", "2027-02-06", "2027-02-06T14:00:00",
                "2027-02-06T14:00-03:00", "+12027-02-06T14:00", 20270206)) {
            assertRejected("startsAt", date, MALFORMED);
        }

        Map.of("capacity", 1_000_000, "priceCents", 100_000_000).forEach((number, max) -> {
            assertRejected(number, null, REQUIRED);
            assertRejected(number, "", REQUIRED);
            assertRejected(number, 0, TOO_SMALL);
            assertRejected(number, -1, TOO_SMALL);
            assertRejected(number, 2.5, MALFORMED);
            assertRejected(number, "abc", MALFORMED);
            assertRejected(number, "10", MALFORMED);
            assertRejected(number, true, MALFORMED);
            assertRejected(number, max + 1, TOO_LARGE);
            assertRejected(number, 4_294_967_297L, TOO_LARGE);
            assertRejected(number, BigInteger.TWO.pow(64).add(BigInteger.ONE), TOO_LARGE);
            assertThat(errorsOf(number, 1)).isEmpty();
            assertThat(errorsOf(number, max)).isEmpty();
        });
    }

    @Test
    void reportsEveryInvalidFieldAtOnce() {
        InvalidFields invalid = catchThrowableOfType(InvalidFields.class,
                () -> EventDetails.of(new Input("", "2026-12-31T20:00", null, 1, 2.5), 2, NOW));

        assertThat(invalid.errors()).containsExactly(error("name", REQUIRED), error("startsAt", NOT_IN_FUTURE),
                error("venue", REQUIRED), error("capacity", BELOW_OCCUPIED), error("priceCents", MALFORMED));
    }

    private static void assertRejected(String field, Object value, FieldError.Code code) {
        assertThat(errorsOf(field, value)).as("%s = %s", field, value).containsExactly(error(field, code));
    }

    private static List<FieldError> errorsOf(String field, Object value) {
        try {
            EventDetails.of(with(field, value), 0, NOW);
            return List.of();
        } catch (InvalidFields invalid) {
            return invalid.errors();
        }
    }

    private static Input with(String field, Object value) {
        return new Input(
                field.equals("name") ? value : "Show no bar",
                field.equals("startsAt") ? value : "2027-02-12T20:00",
                field.equals("venue") ? value : "Bar da Esquina",
                field.equals("capacity") ? value : 10,
                field.equals("priceCents") ? value : 15000);
    }

    private static FieldError error(String field, FieldError.Code code) {
        return new FieldError(field, code);
    }
}
