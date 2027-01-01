package catraca.ticketing.infrastructure;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import catraca.ticketing.domain.OccupiedSeats;
import catraca.ticketing.domain.TicketStatus;

/** Always counted from the tickets; there is no counter to get out of step with them. */
@Repository
class JdbcOccupiedSeats implements OccupiedSeats {

    /** Written in the query, not sent as a parameter, so that the partial index ix_tickets_occupied can be used. */
    private static final String TAKES_A_SEAT = Stream.of(TicketStatus.values())
            .filter(TicketStatus::occupiesSeat)
            .map(status -> "'" + status.name() + "'")
            .collect(Collectors.joining(", ", "status IN (", ")"));

    private final JdbcClient db;

    JdbcOccupiedSeats(JdbcClient db) {
        this.db = db;
    }

    @Override
    public int countFor(UUID eventId) {
        return countForAll(List.of(eventId)).get(eventId);
    }

    @Override
    public Map<UUID, Integer> countForAll(Collection<UUID> eventIds) {
        Map<UUID, Integer> counts = new HashMap<>();
        if (eventIds.isEmpty()) {
            return counts;
        }
        eventIds.forEach(id -> counts.put(id, 0));
        db.sql("SELECT event_id, count(*) AS taken FROM tickets WHERE event_id IN (:events) AND " + TAKES_A_SEAT
                + " GROUP BY event_id")
                .param("events", eventIds)
                .query(row -> {
                    counts.put(row.getObject("event_id", UUID.class), row.getInt("taken"));
                });
        return counts;
    }
}
