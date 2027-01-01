package catraca.ticketing.application;

import java.time.Clock;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventDetails;
import catraca.ticketing.domain.Events;

@Service
public class CreateEvent {

    private static final Logger log = LoggerFactory.getLogger(CreateEvent.class);

    private final Events events;
    private final Clock clock;

    public CreateEvent(Events events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    public Event execute(UUID organizerId, EventDetails.Input input) {
        Event event = Event.draft(organizerId, input, clock.instant());
        events.add(event);
        log.info("Event created: {}", event.id());
        return event;
    }
}
