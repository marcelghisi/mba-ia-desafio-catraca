package catraca.ticketing.api;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import catraca.platform.AccountPrincipal;
import catraca.platform.ErrorBody;
import catraca.ticketing.application.EventDashboard;
import catraca.ticketing.domain.Dashboard;
import catraca.ticketing.domain.EventNotFound;

/** The role is required for the whole prefix, in SecurityConfig. Who owns the event is checked by the use case. */
@RestController
class DashboardController {

    private final EventDashboard eventDashboard;

    DashboardController(EventDashboard eventDashboard) {
        this.eventDashboard = eventDashboard;
    }

    @GetMapping("/api/internal/organizer/events/{eventId}/dashboard")
    DashboardResponse get(@AuthenticationPrincipal AccountPrincipal organizer, @PathVariable String eventId) {
        return DashboardResponse.of(eventDashboard.get(organizer.accountId(), parse(eventId)));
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

    record DashboardResponse(long confirmed, long pending, long checkIns, int availableSeats, long revenueCents,
            long refunded) {

        static DashboardResponse of(Dashboard dashboard) {
            return new DashboardResponse(dashboard.confirmed(), dashboard.pending(), dashboard.checkIns(),
                    dashboard.availableSeats(), dashboard.revenueCents(), dashboard.refunded());
        }
    }
}
