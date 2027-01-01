package catraca.ticketing.domain;

import static catraca.ticketing.domain.CheckInResult.ADMITTED;
import static catraca.ticketing.domain.CheckInResult.ALREADY_USED;
import static catraca.ticketing.domain.CheckInResult.EVENT_CANCELLED;
import static catraca.ticketing.domain.CheckInResult.INVALID_TICKET;
import static catraca.ticketing.domain.CheckInResult.NOT_CONFIRMED;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class CheckInResultTest {

    @Test
    void firstTrueSituationDecides() {
        for (EventStatus event : EventStatus.values()) {
            assertThat(CheckInResult.decide(event, Optional.empty())).as("%s", event).isEqualTo(INVALID_TICKET);
        }
        for (TicketStatus status : TicketStatus.values()) {
            for (boolean checkedIn : new boolean[] {false, true}) {
                assertThat(decide(EventStatus.CANCELLED, status, checkedIn)).as("%s, %s", status, checkedIn)
                        .isEqualTo(EVENT_CANCELLED);
                if (status != TicketStatus.CONFIRMED) {
                    assertThat(decide(EventStatus.PUBLISHED, status, checkedIn)).as("%s, %s", status, checkedIn)
                            .isEqualTo(NOT_CONFIRMED);
                }
            }
        }
        assertThat(decide(EventStatus.PUBLISHED, TicketStatus.CONFIRMED, true)).isEqualTo(ALREADY_USED);
        assertThat(decide(EventStatus.PUBLISHED, TicketStatus.CONFIRMED, false)).isEqualTo(ADMITTED);
    }

    private static CheckInResult decide(EventStatus event, TicketStatus status, boolean checkedIn) {
        return CheckInResult.decide(event,
                Optional.of(new CheckIns.Candidate(UUID.randomUUID(), status, checkedIn)));
    }
}
