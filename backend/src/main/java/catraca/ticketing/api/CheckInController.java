package catraca.ticketing.api;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import catraca.platform.AccountPrincipal;
import catraca.platform.ErrorBody;
import catraca.ticketing.application.CheckInTicket;
import catraca.ticketing.domain.EventNotFound;

/** The role is required for the whole prefix, in SecurityConfig. Who owns the event is checked by the use case. */
@RestController
class CheckInController {

    private final CheckInTicket checkInTicket;

    CheckInController(CheckInTicket checkInTicket) {
        this.checkInTicket = checkInTicket;
    }

    @PostMapping("/api/internal/organizer/events/{eventId}/check-ins")
    CheckInResponse checkIn(@AuthenticationPrincipal AccountPrincipal organizer, @PathVariable String eventId,
            @RequestBody CheckInRequest request) {
        return new CheckInResponse(
                checkInTicket.execute(organizer.accountId(), parse(eventId), request.code()).name());
    }

    /** The content type is fixed so that a browser asking for HTML still gets the JSON error. */
    @ExceptionHandler
    ResponseEntity<ErrorBody> notFound(EventNotFound notFound) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                .body(ErrorBody.of("event_not_found"));
    }

    /** An identifier that could never exist gets the same answer as one that does not exist. */
    private static UUID parse(String eventId) {
        try {
            return UUID.fromString(eventId);
        } catch (IllegalArgumentException malformed) {
            throw new EventNotFound();
        }
    }

    /** Untyped on purpose: reading into String would silently turn a JSON number into text. */
    record CheckInRequest(Object code) {
    }

    record CheckInResponse(String result) {
    }
}
