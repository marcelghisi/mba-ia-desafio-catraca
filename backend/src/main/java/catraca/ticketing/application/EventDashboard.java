package catraca.ticketing.application;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import catraca.ticketing.domain.Dashboard;
import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.TicketGroups;

/** The numbers of an event, for its owner. */
@Service
public class EventDashboard {

    private final OrganizerEvents organizerEvents;
    private final TicketGroups ticketGroups;

    public EventDashboard(OrganizerEvents organizerEvents, TicketGroups ticketGroups) {
        this.organizerEvents = organizerEvents;
        this.ticketGroups = ticketGroups;
    }

    /**
     * Both queries see the same moment. Otherwise a cancellation between them would show an event still on sale with no
     * ticket and every seat free, which never existed. Nothing is locked.
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Dashboard get(UUID organizerId, UUID eventId) {
        Event event = organizerEvents.get(organizerId, eventId);
        return Dashboard.of(event, ticketGroups.of(eventId));
    }
}
