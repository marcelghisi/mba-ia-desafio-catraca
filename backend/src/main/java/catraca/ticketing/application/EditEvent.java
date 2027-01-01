package catraca.ticketing.application;

import java.time.Clock;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventDetails;
import catraca.ticketing.domain.EventNotFound;
import catraca.ticketing.domain.Events;
import catraca.ticketing.domain.OccupiedSeats;

@Service
public class EditEvent {

    private static final Logger log = LoggerFactory.getLogger(EditEvent.class);

    private final Events events;
    private final OccupiedSeats occupiedSeats;
    private final Clock clock;

    public EditEvent(Events events, OccupiedSeats occupiedSeats, Clock clock) {
        this.events = events;
        this.occupiedSeats = occupiedSeats;
        this.clock = clock;
    }

    @Transactional
    public Event execute(UUID organizerId, UUID eventId, EventDetails.Input input) {
        Event event = events.findForUpdate(eventId)
                .filter(found -> found.isOwnedBy(organizerId))
                .orElseThrow(EventNotFound::new);
        Event edited = event.edit(input, occupiedSeats.countFor(eventId), clock.instant());
        events.update(edited);
        log.info("Event edited: {}", eventId);
        return edited;
    }
}
