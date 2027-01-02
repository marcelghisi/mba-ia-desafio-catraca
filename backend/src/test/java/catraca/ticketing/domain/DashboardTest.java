package catraca.ticketing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import catraca.ticketing.domain.TicketGroups.Group;

class DashboardTest {

    private static final int CAPACITY = 100;

    /** One row for each row of the table in section 6 of the spec, with a price and a quantity of its own. */
    @Test
    void countsEachTicketByItsStatus() {
        assertThat(published(new Group(TicketStatus.PENDING, false, 2, 140)))
                .isEqualTo(new Dashboard(0, 2, 0, 98, 0, 0));
        assertThat(published(new Group(TicketStatus.CONFIRMED, false, 3, 300)))
                .isEqualTo(new Dashboard(3, 0, 0, 97, 300, 0));
        assertThat(published(new Group(TicketStatus.CONFIRMED, true, 4, 320)))
                .isEqualTo(new Dashboard(4, 0, 4, 96, 320, 0));
        assertThat(published(new Group(TicketStatus.DECLINED, false, 5, 300)))
                .isEqualTo(new Dashboard(0, 0, 0, 100, 0, 0));
        assertThat(published(new Group(TicketStatus.CANCELLED, false, 6, 360)))
                .isEqualTo(new Dashboard(0, 0, 0, 100, 0, 0));
        assertThat(published(new Group(TicketStatus.REFUNDED, false, 7, 700)))
                .isEqualTo(new Dashboard(0, 0, 0, 100, 0, 7));

        assertThat(published(
                new Group(TicketStatus.PENDING, false, 2, 140),
                new Group(TicketStatus.CONFIRMED, false, 3, 300),
                new Group(TicketStatus.CONFIRMED, true, 4, 320),
                new Group(TicketStatus.DECLINED, false, 5, 300),
                new Group(TicketStatus.CANCELLED, false, 6, 360),
                new Group(TicketStatus.REFUNDED, false, 7, 700),
                new Group(TicketStatus.REFUNDED, true, 8, 800)))
                .isEqualTo(new Dashboard(7, 2, 4, 91, 620, 15));
    }

    @Test
    void eventWithoutTicketsHasOnlyFreeSeats() {
        for (EventStatus status : List.of(EventStatus.DRAFT, EventStatus.PUBLISHED)) {
            assertThat(Dashboard.of(event(status), List.of())).as("%s", status)
                    .isEqualTo(new Dashboard(0, 0, 0, CAPACITY, 0, 0));
        }
    }

    /** The mistake of the first attempt at the product: the ticket keeps its price and its check-in as a record. */
    @Test
    void refundedTicketIsNeitherRevenueNorCheckIn() {
        assertThat(Dashboard.of(event(EventStatus.CANCELLED),
                List.of(new Group(TicketStatus.REFUNDED, true, 1, 10_000))))
                .isEqualTo(new Dashboard(0, 0, 0, 0, 0, 1));
    }

    @Test
    void cancelledEventHasNoSeats() {
        assertThat(Dashboard.of(event(EventStatus.CANCELLED), List.of()))
                .isEqualTo(new Dashboard(0, 0, 0, 0, 0, 0));
    }

    @Test
    void addsUpPastThirtyTwoBits() {
        long paid = 100_000_000L * CAPACITY / 2;

        assertThat(published(new Group(TicketStatus.CONFIRMED, false, 50, paid),
                new Group(TicketStatus.CONFIRMED, true, 50, paid)).revenueCents()).isEqualTo(10_000_000_000L);
    }

    private static Dashboard published(Group... groups) {
        return Dashboard.of(event(EventStatus.PUBLISHED), List.of(groups));
    }

    private static Event event(EventStatus status) {
        return new Event(UUID.randomUUID(), UUID.randomUUID(),
                new EventDetails("Show no bar", Instant.parse("2027-02-12T23:00:00Z"), "Bar da Esquina", CAPACITY,
                        15000),
                status);
    }
}
