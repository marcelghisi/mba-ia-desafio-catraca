package catraca.ticketing.application;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventNotFound;
import catraca.ticketing.domain.Events;

@Service
public class PublishEvent {

    private static final Logger log = LoggerFactory.getLogger(PublishEvent.class);

    private final Events events;

    public PublishEvent(Events events) {
        this.events = events;
    }

    @Transactional
    public Event execute(UUID organizerId, UUID eventId) {
        Event event = events.findForUpdate(eventId)
                .filter(found -> found.isOwnedBy(organizerId))
                .orElseThrow(EventNotFound::new);
        Event published = event.publish();
        events.update(published);
        log.info("Event published: {}", eventId);
        return published;
    }
}
