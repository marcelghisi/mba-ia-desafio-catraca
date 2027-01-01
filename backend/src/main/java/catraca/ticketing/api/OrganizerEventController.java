package catraca.ticketing.api;

import java.time.OffsetDateTime;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import catraca.platform.AccountPrincipal;
import catraca.platform.ErrorBody;
import catraca.ticketing.application.CancelEvent;
import catraca.ticketing.application.CreateEvent;
import catraca.ticketing.application.EditEvent;
import catraca.ticketing.application.OrganizerEvents;
import catraca.ticketing.application.PublishEvent;
import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventCancelled;
import catraca.ticketing.domain.EventDetails;
import catraca.ticketing.domain.EventNotFound;
import catraca.ticketing.domain.EventNotPublished;

/** The role is required for the whole prefix, in SecurityConfig. Who owns the event is checked by each use case. */
@RestController
@RequestMapping("/api/internal/organizer/events")
class OrganizerEventController {

    private final OrganizerEvents organizerEvents;
    private final CreateEvent createEvent;
    private final EditEvent editEvent;
    private final PublishEvent publishEvent;
    private final CancelEvent cancelEvent;

    OrganizerEventController(OrganizerEvents organizerEvents, CreateEvent createEvent, EditEvent editEvent,
            PublishEvent publishEvent, CancelEvent cancelEvent) {
        this.organizerEvents = organizerEvents;
        this.createEvent = createEvent;
        this.editEvent = editEvent;
        this.publishEvent = publishEvent;
        this.cancelEvent = cancelEvent;
    }

    @GetMapping
    List<EventSummaryResponse> list(@AuthenticationPrincipal AccountPrincipal organizer) {
        return organizerEvents.list(organizer.accountId()).stream().map(EventSummaryResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    EventResponse create(@AuthenticationPrincipal AccountPrincipal organizer, @RequestBody EventRequest request) {
        return EventResponse.of(createEvent.execute(organizer.accountId(), request.toInput()));
    }

    @GetMapping("/{eventId}")
    EventResponse get(@AuthenticationPrincipal AccountPrincipal organizer, @PathVariable String eventId) {
        return EventResponse.of(organizerEvents.get(organizer.accountId(), parse(eventId)));
    }

    @PutMapping("/{eventId}")
    EventResponse edit(@AuthenticationPrincipal AccountPrincipal organizer, @PathVariable String eventId,
            @RequestBody EventRequest request) {
        return EventResponse.of(editEvent.execute(organizer.accountId(), parse(eventId), request.toInput()));
    }

    @PostMapping("/{eventId}/publication")
    EventResponse publish(@AuthenticationPrincipal AccountPrincipal organizer, @PathVariable String eventId) {
        return EventResponse.of(publishEvent.execute(organizer.accountId(), parse(eventId)));
    }

    @PostMapping("/{eventId}/cancellation")
    EventResponse cancel(@AuthenticationPrincipal AccountPrincipal organizer, @PathVariable String eventId) {
        return EventResponse.of(cancelEvent.execute(organizer.accountId(), parse(eventId)));
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> notFound(EventNotFound notFound) {
        return respond(HttpStatus.NOT_FOUND, "event_not_found");
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> cancelled(EventCancelled cancelled) {
        return respond(HttpStatus.CONFLICT, "event_cancelled");
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> notPublished(EventNotPublished notPublished) {
        return respond(HttpStatus.CONFLICT, "event_not_published");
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
            throw new EventNotFound();
        }
    }

    /** Untyped on purpose: reading into int would silently turn 2.5 into 2. The domain checks each value. */
    record EventRequest(Object name, Object startsAt, Object venue, Object capacity, Object priceCents) {

        EventDetails.Input toInput() {
            return new EventDetails.Input(name, startsAt, venue, capacity, priceCents);
        }
    }

    record EventSummaryResponse(UUID id, String name, OffsetDateTime startsAt, String status) {

        static EventSummaryResponse of(Event event) {
            return new EventSummaryResponse(event.id(), event.details().name(), startOf(event),
                    event.status().name());
        }
    }

    record EventResponse(UUID id, String name, OffsetDateTime startsAt, String venue, int capacity, long priceCents,
            String status) {

        static EventResponse of(Event event) {
            EventDetails details = event.details();
            return new EventResponse(event.id(), details.name(), startOf(event), details.venue(), details.capacity(),
                    details.priceCents(), event.status().name());
        }
    }

    private static OffsetDateTime startOf(Event event) {
        return event.details().startsAt().atZone(EventDetails.TIME_ZONE).toOffsetDateTime();
    }
}
