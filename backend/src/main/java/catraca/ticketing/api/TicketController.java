package catraca.ticketing.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import catraca.platform.AccountPrincipal;
import catraca.platform.ErrorBody;
import catraca.ticketing.application.MyTickets;
import catraca.ticketing.application.PurchaseTicket;
import catraca.ticketing.domain.Buyer;
import catraca.ticketing.domain.CardNumber;
import catraca.ticketing.domain.EventNotAvailable;
import catraca.ticketing.domain.SoldOut;
import catraca.ticketing.domain.Tickets;

/** The participant role is required in SecurityConfig, route by route. */
@RestController
class TicketController {

    private final PurchaseTicket purchaseTicket;
    private final MyTickets myTickets;

    TicketController(PurchaseTicket purchaseTicket, MyTickets myTickets) {
        this.purchaseTicket = purchaseTicket;
        this.myTickets = myTickets;
    }

    @PostMapping("/api/internal/events/{eventId}/purchases")
    @ResponseStatus(HttpStatus.CREATED)
    TicketResponse purchase(@AuthenticationPrincipal AccountPrincipal participant, @PathVariable String eventId,
            @RequestBody PurchaseRequest request) {
        // The card is checked before the event, even when the event does not exist.
        CardNumber card = CardNumber.of(request.cardNumber());
        return TicketResponse.of(purchaseTicket.execute(new Buyer(participant.accountId()), parse(eventId), card));
    }

    @GetMapping("/api/internal/tickets")
    List<TicketResponse> list(@AuthenticationPrincipal AccountPrincipal participant) {
        return myTickets.list(new Buyer(participant.accountId())).stream().map(TicketResponse::of).toList();
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> notAvailable(EventNotAvailable notAvailable) {
        return respond(HttpStatus.NOT_FOUND, "event_not_available");
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> soldOut(SoldOut soldOut) {
        return respond(HttpStatus.CONFLICT, "sold_out");
    }

    /** The content type is fixed so that a browser asking for HTML still gets the JSON error. */
    private static ResponseEntity<ErrorBody> respond(HttpStatus status, String error) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(ErrorBody.of(error));
    }

    /** An identifier that could never exist gets the same answer as one that does not exist. */
    private static UUID parse(String eventId) {
        try {
            return UUID.fromString(eventId);
        } catch (IllegalArgumentException malformed) {
            throw new EventNotAvailable();
        }
    }

    /** Untyped on purpose: reading into String would silently turn a JSON number into text. */
    record PurchaseRequest(Object cardNumber) {
    }

    record TicketResponse(UUID id, String eventName, String status, String code) {

        static TicketResponse of(Tickets.WithEvent bought) {
            return new TicketResponse(bought.ticket().id(), bought.eventName(), bought.ticket().status().name(),
                    bought.ticket().code().value());
        }
    }
}
