package catraca.ticketing.domain;

import java.util.UUID;

/** @param answer what the gateway will answer; stored with the ticket, so that none is lost if the process stops */
public record Ticket(UUID id, UUID eventId, Buyer buyer, TicketCode code, TicketStatus status, long pricePaidCents,
        boolean checkedIn, PaymentGateway.Answer answer) {

    /** Keeps the price of this moment: changing the event later does not touch it. */
    public static Ticket pending(Event event, Buyer buyer, TicketCode code, PaymentGateway.Answer answer) {
        return new Ticket(UUID.randomUUID(), event.id(), buyer, code, TicketStatus.PENDING,
                event.details().priceCents(), false, answer);
    }
}
