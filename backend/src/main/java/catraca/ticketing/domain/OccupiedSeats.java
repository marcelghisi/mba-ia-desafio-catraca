package catraca.ticketing.domain;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Seats already taken by tickets. */
public interface OccupiedSeats {

    /** To decide on a change, call it only after {@link Events#findForUpdate}, which keeps the number from changing. */
    int countFor(UUID eventId);

    /** One entry for each event asked, even with no seat taken. */
    Map<UUID, Integer> countForAll(Collection<UUID> eventIds);
}
