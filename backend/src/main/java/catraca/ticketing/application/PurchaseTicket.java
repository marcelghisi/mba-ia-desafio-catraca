package catraca.ticketing.application;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import catraca.ticketing.domain.Buyer;
import catraca.ticketing.domain.CardNumber;
import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventNotAvailable;
import catraca.ticketing.domain.Events;
import catraca.ticketing.domain.OccupiedSeats;
import catraca.ticketing.domain.PaymentGateway;
import catraca.ticketing.domain.Ticket;
import catraca.ticketing.domain.TicketCode;
import catraca.ticketing.domain.Tickets;

/** The only way to take a seat, whatever the channel. */
@Service
public class PurchaseTicket {

    private static final Logger log = LoggerFactory.getLogger(PurchaseTicket.class);

    private final Events events;
    private final OccupiedSeats occupiedSeats;
    private final PaymentGateway gateway;
    private final Tickets tickets;

    public PurchaseTicket(Events events, OccupiedSeats occupiedSeats, PaymentGateway gateway, Tickets tickets) {
        this.events = events;
        this.occupiedSeats = occupiedSeats;
        this.gateway = gateway;
        this.tickets = tickets;
    }

    /** The gateway is called with the event already locked, so that waiting for the lock never shortens its delay. */
    @Transactional
    public Tickets.WithEvent execute(Buyer buyer, UUID eventId, CardNumber card) {
        Event event = events.findForUpdate(eventId).orElseThrow(EventNotAvailable::new);
        event.refuseIfNotOnSale(occupiedSeats.countFor(eventId));
        PaymentGateway.Answer answer = gateway.charge(card);
        Ticket ticket;
        do {
            ticket = Ticket.pending(event, buyer, TicketCode.draw(), answer);
        } while (!tickets.add(ticket));
        log.info("Ticket purchased: {}", ticket.id());
        return new Tickets.WithEvent(ticket, event.details().name());
    }
}
