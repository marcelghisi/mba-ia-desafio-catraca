package catraca.ticketing.application;

import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import catraca.ticketing.domain.CheckInResult;
import catraca.ticketing.domain.CheckIns;
import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventNotFound;
import catraca.ticketing.domain.Events;
import catraca.ticketing.domain.TypedCode;

/** The only place that lets a ticket in. */
@Service
public class CheckInTicket {

    private static final Logger log = LoggerFactory.getLogger(CheckInTicket.class);

    private final Events events;
    private final CheckIns checkIns;

    public CheckInTicket(Events events, CheckIns checkIns) {
        this.events = events;
        this.checkIns = checkIns;
    }

    /**
     * The ticket is read only after the event is locked, in another query, so that it already shows what a previous
     * check-in or a cancellation did to it.
     *
     * @param typedCode value as it came, checked only after the event, so that a foreign event is never revealed
     */
    @Transactional
    public CheckInResult execute(UUID organizerId, UUID eventId, Object typedCode) {
        Event event = events.findForUpdate(eventId)
                .filter(found -> found.isOwnedBy(organizerId))
                .orElseThrow(EventNotFound::new);
        TypedCode code = TypedCode.of(typedCode);
        Optional<CheckIns.Candidate> ticket = code.mayExist() ? checkIns.find(eventId, code) : Optional.empty();
        CheckInResult result = CheckInResult.decide(event.status(), ticket);
        String ticketId = ticket.map(found -> found.ticketId().toString()).orElse("no ticket");
        if (result == CheckInResult.ADMITTED && !checkIns.markUsed(ticket.orElseThrow().ticketId())) {
            throw new IllegalStateException("Ticket could not be marked: " + ticketId);
        }
        log.info("Check-in {}: {}", result, ticketId);
        return result;
    }
}
