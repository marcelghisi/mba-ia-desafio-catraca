package catraca.ticketing.application;

import java.util.UUID;

import org.springframework.stereotype.Service;

import catraca.ticketing.domain.Ticket;
import catraca.ticketing.domain.TicketNotFound;
import catraca.ticketing.domain.Tickets;

/** Any ticket, whatever the channel that sold it: only for whoever may see them all. */
@Service
public class FindTicket {

    private final Tickets tickets;

    public FindTicket(Tickets tickets) {
        this.tickets = tickets;
    }

    public Ticket execute(UUID ticketId) {
        return tickets.find(ticketId).orElseThrow(TicketNotFound::new);
    }
}
