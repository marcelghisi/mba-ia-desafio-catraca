package catraca.ticketing.application;

import java.util.List;

import org.springframework.stereotype.Service;

import catraca.ticketing.domain.Buyer;
import catraca.ticketing.domain.Tickets;

/** What a participant can see of tickets: only their own. */
@Service
public class MyTickets {

    private final Tickets tickets;

    public MyTickets(Tickets tickets) {
        this.tickets = tickets;
    }

    public List<Tickets.WithEvent> list(Buyer buyer) {
        return tickets.boughtBy(buyer);
    }
}
