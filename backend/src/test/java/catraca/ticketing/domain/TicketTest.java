package catraca.ticketing.domain;

import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import catraca.shared.FieldError;
import catraca.shared.InvalidFields;

class TicketTest {

    private static final String DIGITS = "4000123456780001";

    @Test
    void newTicketIsPendingWithCurrentPrice() {
        Event event = new Event(UUID.randomUUID(), UUID.randomUUID(),
                new EventDetails("Show no bar", Instant.parse("2027-02-12T23:00:00Z"), "Bar da Esquina", 5, 15000),
                EventStatus.PUBLISHED);
        Buyer buyer = new Buyer(UUID.randomUUID());
        TicketCode code = TicketCode.draw();
        var answer = new PaymentGateway.Answer(TicketStatus.CONFIRMED, Instant.parse("2027-01-01T14:00:03Z"));

        Ticket ticket = Ticket.pending(event, buyer, code, answer);

        assertThat(ticket.id()).isNotNull();
        assertThat(ticket).isEqualTo(
                new Ticket(ticket.id(), event.id(), buyer, code, TicketStatus.PENDING, 15000, false, answer));
    }

    @Test
    void onlyPendingAndConfirmedOccupySeats() {
        assertThat(Stream.of(TicketStatus.values()).filter(TicketStatus::occupiesSeat))
                .containsExactly(TicketStatus.PENDING, TicketStatus.CONFIRMED);
    }

    @Test
    void cancellationRefundsConfirmedAndCancelsPending() {
        assertThat(TicketStatus.PENDING.afterEventCancellation()).isEqualTo(TicketStatus.CANCELLED);
        assertThat(TicketStatus.CONFIRMED.afterEventCancellation()).isEqualTo(TicketStatus.REFUNDED);
        for (TicketStatus settled : List.of(TicketStatus.DECLINED, TicketStatus.CANCELLED, TicketStatus.REFUNDED)) {
            assertThat(settled.afterEventCancellation()).isEqualTo(settled);
        }
    }

    @Test
    void codeUsesOnlyUnambiguousCharacters() {
        List<String> codes = Stream.generate(TicketCode::draw).limit(5_000).map(TicketCode::value).toList();

        assertThat(codes).allMatch(code -> code.matches("[A-Y2-9]{8}")).noneMatch(code -> code.matches(".*[IO].*"));
        assertThat(codes).doesNotHaveDuplicates();
        // Every allowed character shows up: 8 digits and 23 letters.
        assertThat(String.join("", codes).chars().distinct().count()).isEqualTo(31);
    }

    @Test
    void acceptsOnlySixteenDigits() {
        assertThat(CardNumber.of(DIGITS).lastFour()).isEqualTo("0001");

        for (Object malformed : List.of(DIGITS.substring(1), DIGITS + "1", "400000000000000a", "4000 0000 0000 0001",
                "4000-0000-0000-0001", " " + DIGITS, DIGITS + "\n", "400000000000000\u0661", 4000123456780001L)) {
            assertRefused(malformed, MALFORMED);
        }
        assertRefused(null, REQUIRED);
        assertRefused("", REQUIRED);
        assertRefused("  ", REQUIRED);
    }

    @Test
    void cardNumberNeverShowsItself() {
        assertThat(CardNumber.of(DIGITS).toString()).doesNotContain(DIGITS).doesNotContainPattern("\\d");
    }

    private static void assertRefused(Object raw, FieldError.Code code) {
        assertThatExceptionOfType(InvalidFields.class).as("%s", raw)
                .isThrownBy(() -> CardNumber.of(raw))
                .satisfies(e -> assertThat(e.errors()).containsExactly(new FieldError("cardNumber", code)));
    }
}
