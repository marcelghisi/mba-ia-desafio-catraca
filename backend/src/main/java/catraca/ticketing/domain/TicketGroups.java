package catraca.ticketing.domain;

import java.util.List;
import java.util.UUID;

/** The tickets of an event added up by situation: nothing here depends on who bought them. */
public interface TicketGroups {

    /** A situation with no ticket has no group. */
    List<Group> of(UUID eventId);

    /** @param paidCents what was paid for all the tickets of the group */
    record Group(TicketStatus status, boolean checkedIn, long tickets, long paidCents) {
    }
}
