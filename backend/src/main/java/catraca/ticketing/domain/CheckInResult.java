package catraca.ticketing.domain;

import java.util.Optional;

/** The situations of a code at the door, in the order in which they are checked: the first true one counts. */
public enum CheckInResult {

    INVALID_TICKET, EVENT_CANCELLED, NOT_CONFIRMED, ALREADY_USED, ADMITTED;

    /** @param found empty when the code does not belong to a ticket of the event */
    public static CheckInResult decide(EventStatus event, Optional<CheckIns.Candidate> found) {
        if (found.isEmpty()) {
            return INVALID_TICKET;
        }
        if (event == EventStatus.CANCELLED) {
            return EVENT_CANCELLED;
        }
        CheckIns.Candidate ticket = found.get();
        if (ticket.status() != TicketStatus.CONFIRMED) {
            return NOT_CONFIRMED;
        }
        return ticket.checkedIn() ? ALREADY_USED : ADMITTED;
    }
}
