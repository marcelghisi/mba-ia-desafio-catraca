package catraca.ticketing.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import catraca.platform.ErrorBody;
import catraca.shared.InvalidFields;
import catraca.ticketing.application.FindTicket;
import catraca.ticketing.application.PurchaseTicket;
import catraca.ticketing.application.Showcase;
import catraca.ticketing.domain.Buyer;
import catraca.ticketing.domain.BuyerEmail;
import catraca.ticketing.domain.CardNumber;
import catraca.ticketing.domain.EventDetails;
import catraca.ticketing.domain.EventNotAvailable;
import catraca.ticketing.domain.SoldOut;
import catraca.ticketing.domain.Ticket;
import catraca.ticketing.domain.TicketNotFound;
import catraca.ticketing.domain.TicketStatus;

/** Fixed contract of the brief, in api/partner.yaml. The key is required in PartnerSecurityConfig. */
@RestController
@RequestMapping("/api/partner")
class PartnerController {

    private final Showcase showcase;
    private final PurchaseTicket purchaseTicket;
    private final FindTicket findTicket;

    PartnerController(Showcase showcase, PurchaseTicket purchaseTicket, FindTicket findTicket) {
        this.showcase = showcase;
        this.purchaseTicket = purchaseTicket;
        this.findTicket = findTicket;
    }

    @GetMapping("/events")
    List<EventResponse> events() {
        return showcase.list().stream().map(EventResponse::of).toList();
    }

    @PostMapping("/events/{eventId}/purchases")
    @ResponseStatus(HttpStatus.ACCEPTED)
    PurchaseResponse purchase(@PathVariable String eventId, @RequestBody PurchaseRequest request) {
        // The body is checked before the event, even when the event does not exist.
        Buyer buyer = new Buyer(BuyerEmail.of(request.buyerEmail()));
        CardNumber card = CardNumber.of(request.cardNumber());
        return PurchaseResponse.of(
                purchaseTicket.execute(buyer, parse(eventId, EventNotAvailable::new), card).ticket());
    }

    @GetMapping("/tickets/{ticketId}")
    TicketResponse ticket(@PathVariable String ticketId) {
        return TicketResponse.of(findTicket.execute(parse(ticketId, TicketNotFound::new)));
    }

    /** Only the code goes out: the contract has no list of fields. */
    @ExceptionHandler
    ResponseEntity<ErrorBody> invalidFields(InvalidFields invalid) {
        return respond(HttpStatus.UNPROCESSABLE_CONTENT, "invalid_request");
    }

    /** The contract has no 415: a body that is not JSON is an invalid body. */
    @ExceptionHandler
    ResponseEntity<ErrorBody> notJson(HttpMediaTypeNotSupportedException unsupported) {
        return respond(HttpStatus.UNPROCESSABLE_CONTENT, "invalid_request");
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> notAvailable(EventNotAvailable notAvailable) {
        return respond(HttpStatus.NOT_FOUND, "event_not_available");
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> soldOut(SoldOut soldOut) {
        return respond(HttpStatus.CONFLICT, "sold_out");
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> ticketNotFound(TicketNotFound notFound) {
        return respond(HttpStatus.NOT_FOUND, "ticket_not_found");
    }

    private static ResponseEntity<ErrorBody> respond(HttpStatus status, String error) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(ErrorBody.of(error));
    }

    /** An identifier that could never exist gets the same answer as one that does not exist. */
    private static UUID parse(String id, Supplier<RuntimeException> notFound) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException malformed) {
            throw notFound.get();
        }
    }

    private static String valueOf(TicketStatus status) {
        return status.name().toLowerCase(Locale.ROOT);
    }

    /** Untyped on purpose: reading into String would silently turn a JSON number into text. */
    record PurchaseRequest(Object buyerEmail, Object cardNumber) {

        @Override
        public String toString() {
            return "PurchaseRequest[hidden]";
        }
    }

    record PurchaseResponse(UUID ticketId, String code, String status) {

        static PurchaseResponse of(Ticket ticket) {
            return new PurchaseResponse(ticket.id(), ticket.code().value(), valueOf(ticket.status()));
        }
    }

    record TicketResponse(UUID ticketId, String code, UUID eventId, String status, boolean checkedIn) {

        static TicketResponse of(Ticket ticket) {
            return new TicketResponse(ticket.id(), ticket.code().value(), ticket.eventId(), valueOf(ticket.status()),
                    ticket.checkedIn());
        }
    }

    record EventResponse(UUID id, String name, OffsetDateTime startsAt, long priceCents, int availableSeats) {

        static EventResponse of(Showcase.Item item) {
            EventDetails details = item.event().details();
            return new EventResponse(item.event().id(), details.name(),
                    details.startsAt().atZone(EventDetails.TIME_ZONE).toOffsetDateTime(), details.priceCents(),
                    item.availableSeats());
        }
    }
}
