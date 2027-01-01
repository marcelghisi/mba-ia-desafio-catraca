package catraca.ticketing.application;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.Events;
import catraca.ticketing.domain.OccupiedSeats;

/** Events on sale, open to anyone. */
@Service
public class Showcase {

    private final Events events;
    private final OccupiedSeats occupiedSeats;

    public Showcase(Events events, OccupiedSeats occupiedSeats) {
        this.events = events;
        this.occupiedSeats = occupiedSeats;
    }

    /** Both queries see the same moment, so that a capacity never comes with the tickets of a later one. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Item> list() {
        List<Event> published = events.published();
        Map<UUID, Integer> occupied = occupiedSeats.countForAll(published.stream().map(Event::id).toList());
        return published.stream()
                .map(event -> new Item(event, event.availableSeats(occupied.get(event.id()))))
                .toList();
    }

    public record Item(Event event, int availableSeats) {
    }
}
