package catraca.ticketing.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import catraca.ticketing.application.Showcase;
import catraca.ticketing.domain.EventDetails;

/** Fixed contract of the brief, in api/partner.yaml. The key is required in PartnerSecurityConfig. */
@RestController
@RequestMapping("/api/partner")
class PartnerController {

    private final Showcase showcase;

    PartnerController(Showcase showcase) {
        this.showcase = showcase;
    }

    @GetMapping("/events")
    List<EventResponse> events() {
        return showcase.list().stream().map(EventResponse::of).toList();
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
