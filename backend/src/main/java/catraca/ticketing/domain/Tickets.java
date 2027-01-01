package catraca.ticketing.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface Tickets {

    /** @return false when the code already belongs to another ticket, and then nothing is stored */
    boolean add(Ticket ticket);

    Optional<Ticket> find(UUID id);

    /** From the latest purchase to the earliest. */
    List<WithEvent> boughtBy(Buyer buyer);

    /**
     * Gives up to {@code limit} tickets the answer that is due. Only pending ones change, whatever happens to them at
     * the same time.
     *
     * @return how many changed
     */
    int applyDueAnswers(Instant now, int limit);

    record WithEvent(Ticket ticket, String eventName) {
    }
}
