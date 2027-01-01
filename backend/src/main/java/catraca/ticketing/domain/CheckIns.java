package catraca.ticketing.domain;

import java.util.Optional;
import java.util.UUID;

/** The tickets as the check-in sees them: nothing here depends on who bought them. */
public interface CheckIns {

    /** A ticket of another event is not found, just like a code that does not exist. */
    Optional<Candidate> find(UUID eventId, TypedCode code);

    /** @return false when the ticket is not confirmed or has already been used, and then nothing is stored */
    boolean markUsed(UUID ticketId);

    record Candidate(UUID ticketId, TicketStatus status, boolean checkedIn) {
    }
}
