package catraca.ticketing.application;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventNotFound;
import catraca.ticketing.domain.Events;

/** What an organizer can see of events: only their own. */
@Service
public class OrganizerEvents {

    private final Events events;

    public OrganizerEvents(Events events) {
        this.events = events;
    }

    public List<Event> list(UUID organizerId) {
        return events.ownedBy(organizerId);
    }

    public Event get(UUID organizerId, UUID eventId) {
        return events.find(eventId)
                .filter(found -> found.isOwnedBy(organizerId))
                .orElseThrow(EventNotFound::new);
    }
}
