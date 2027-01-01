package catraca.ticketing.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Lists go from the nearest date to the farthest. */
public interface Events {

    void add(Event event);

    Optional<Event> find(UUID id);

    /**
     * Also locks the event until the end of the transaction. Whatever changes an event or takes its seats starts here
     * and counts seats only in a later query, so that the count already includes who held the lock before.
     */
    Optional<Event> findForUpdate(UUID id);

    void update(Event event);

    List<Event> ownedBy(UUID organizerId);

    List<Event> published();
}
