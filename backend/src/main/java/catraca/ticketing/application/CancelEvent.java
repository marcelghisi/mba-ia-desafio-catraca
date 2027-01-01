package catraca.ticketing.application;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventNotFound;
import catraca.ticketing.domain.Events;
import catraca.ticketing.domain.Tickets;

@Service
public class CancelEvent {

    private static final Logger log = LoggerFactory.getLogger(CancelEvent.class);

    private final Events events;
    private final Tickets tickets;

    public CancelEvent(Events events, Tickets tickets) {
        this.events = events;
        this.tickets = tickets;
    }

    /** The event is locked before its tickets, always in this order, so that nobody waits in a circle. */
    @Transactional
    public Event execute(UUID organizerId, UUID eventId) {
        Event event = events.findForUpdate(eventId)
                .filter(found -> found.isOwnedBy(organizerId))
                .orElseThrow(EventNotFound::new);
        Event cancelled = event.cancel();
        events.update(cancelled);
        int changed = tickets.followCancellationOf(eventId);
        log.info("Event cancelled: {}, tickets changed: {}", eventId, changed);
        return cancelled;
    }
}
