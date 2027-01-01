package catraca.ticketing.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import catraca.ticketing.application.Showcase;
import catraca.ticketing.domain.EventDetails;

@RestController
class ShowcaseController {

    private final Showcase showcase;

    ShowcaseController(Showcase showcase) {
        this.showcase = showcase;
    }

    @GetMapping("/api/internal/events")
    List<ShowcaseEventResponse> list() {
        return showcase.list().stream().map(ShowcaseEventResponse::of).toList();
    }

    /** Public: nothing about the organizer goes in here. */
    record ShowcaseEventResponse(UUID id, String name, OffsetDateTime startsAt, String venue, long priceCents,
            int availableSeats) {

        static ShowcaseEventResponse of(Showcase.Item item) {
            EventDetails details = item.event().details();
            return new ShowcaseEventResponse(item.event().id(), details.name(),
                    details.startsAt().atZone(EventDetails.TIME_ZONE).toOffsetDateTime(), details.venue(),
                    details.priceCents(), item.availableSeats());
        }
    }
}
