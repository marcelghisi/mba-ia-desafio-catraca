package catraca.ticketing.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import catraca.support.EventDraft;
import tools.jackson.databind.JsonNode;

class ShowcaseApiTest extends EventApiTest {

    @Test
    void showcaseListsOnlyPublished() {
        String draft = create(new EventDraft());
        String published = createPublished(new EventDraft());
        String cancelled = createPublished(new EventDraft());
        cancelInDatabase(cancelled);

        assertThat(idsOf(showcase())).contains(published).doesNotContain(draft, cancelled);
    }

    @Test
    void showcaseKeepsPublishedEventAfterItsDate() {
        String id = createPublished(new EventDraft());
        moveToYesterday(id);

        assertThat(idsOf(showcase())).contains(id);
    }

    @Test
    void showcaseDoesNotRevealOrganizer() {
        EventDraft draft = new EventDraft().with("startsAt", "2099-02-06T14:00");
        String id = createPublished(draft);

        JsonNode event = showcase().stream().filter(each -> each.get("id").asString().equals(id)).findAny().orElseThrow();

        assertThat(event.propertyNames())
                .containsExactlyInAnyOrder("id", "name", "startsAt", "venue", "priceCents", "availableSeats");
        assertThat(event.get("name").asString()).isEqualTo(draft.name());
        assertThat(event.get("startsAt").asString()).isEqualTo("2099-02-06T14:00:00-03:00");
        assertThat(event.get("venue").asString()).isEqualTo("Bar da Esquina");
        assertThat(event.get("priceCents").asInt()).isEqualTo(10000);
        assertThat(event.get("availableSeats").asInt()).isEqualTo(10);
    }

    @Test
    void showcaseGoesFromTheNearestDateToTheFarthest() {
        String far = createPublished(new EventDraft().with("startsAt", EventDraft.inDays(40)));
        String near = createPublished(new EventDraft().with("startsAt", EventDraft.inDays(20)));

        assertThat(idsOf(showcase())).containsSubsequence(List.of(near, far));
    }
}
