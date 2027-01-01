package catraca.ticketing.domain;

import java.time.Instant;

/** Charges a card. The answer comes later, but what it will be and when is already known, so both can be stored. */
public interface PaymentGateway {

    Answer charge(CardNumber card);

    /** @param status what the ticket becomes if it is still pending at that time */
    record Answer(TicketStatus status, Instant at) {
    }
}
