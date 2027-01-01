package catraca.ticketing.api;

import static catraca.support.ApiClient.ORGANIZER_EVENTS;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import catraca.support.EventDraft;
import catraca.support.Json;
import tools.jackson.databind.JsonNode;

class OrganizerEventApiTest extends EventApiTest {

    @Test
    void createsDraftAndReadsItBack() {
        EventDraft draft = new EventDraft().with("startsAt", "2099-02-06T14:00").with("status", "PUBLISHED");

        HttpResponse<String> response = owner.postJson(ORGANIZER_EVENTS, draft.json());

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode event = Json.body(response);
        assertThat(event.get("name").asString()).isEqualTo(draft.name());
        assertThat(event.get("startsAt").asString()).isEqualTo("2099-02-06T14:00:00-03:00");
        assertThat(event.get("venue").asString()).isEqualTo("Bar da Esquina");
        assertThat(event.get("capacity").asInt()).isEqualTo(10);
        assertThat(event.get("priceCents").asInt()).isEqualTo(10000);
        assertThat(event.get("status").asString()).isEqualTo("DRAFT");
        HttpResponse<String> stored = owner.get(pathOf(event.get("id").asString()));
        assertThat(stored.statusCode()).isEqualTo(200);
        assertThat(stored.body()).isEqualTo(response.body());
    }

    @Test
    void rejectsInvalidFields() {
        int before = ownEvents().size();

        assertRejected(new EventDraft().with("startsAt", EventDraft.inDays(-1)), "startsAt", "not_in_future");
        assertRejected(new EventDraft().with("capacity", 0), "capacity", "too_small");
        assertRejected(new EventDraft().with("capacity", -1), "capacity", "too_small");
        assertRejected(new EventDraft().with("capacity", 2.5), "capacity", "malformed");
        assertRejected(new EventDraft().with("capacity", "abc"), "capacity", "malformed");
        assertRejected(new EventDraft().with("capacity", 1_000_001), "capacity", "too_large");
        assertRejected(new EventDraft().with("priceCents", 0), "priceCents", "too_small");
        assertRejected(new EventDraft().with("priceCents", 10.5), "priceCents", "malformed");
        assertRejected(new EventDraft().with("priceCents", 9_999_999_999L), "priceCents", "too_large");
        assertRejected(new EventDraft().with("name", "a".repeat(201)), "name", "too_long");
        assertRejected(new EventDraft().with("name", Map.of()), "name", "malformed");
        for (String field : List.of("name", "startsAt", "venue", "capacity", "priceCents")) {
            assertRejected(new EventDraft().without(field), field, "required");
            assertRejected(new EventDraft().with(field, ""), field, "required");
        }

        assertThat(ownEvents()).hasSize(before);
    }

    @Test
    void pointsAtEveryInvalidFieldAtOnce() {
        HttpResponse<String> response = owner.postJson(ORGANIZER_EVENTS, "{}");

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(Json.body(response).get("fields").valueStream().map(field -> field.get("field").asString()))
                .containsExactly("name", "startsAt", "venue", "capacity", "priceCents");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "[]", "null"})
    void rejectsUnreadableBody(String body) {
        HttpResponse<String> response = owner.postJson(ORGANIZER_EVENTS, body);

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(Json.body(response).get("error").asString()).isEqualTo("invalid_request");
    }

    @Test
    void listsFromTheNearestDateToTheFarthest() {
        String far = create(new EventDraft().with("startsAt", EventDraft.inDays(40)));
        String near = create(new EventDraft().with("startsAt", EventDraft.inDays(20)));
        String middle = create(new EventDraft().with("startsAt", EventDraft.inDays(30)));
        cancelInDatabase(middle);

        List<JsonNode> events = ownEvents();

        assertThat(idsOf(events)).containsSubsequence(near, middle, far);
        assertThat(events).filteredOn(event -> event.get("id").asString().equals(middle))
                .singleElement().satisfies(event -> assertThat(event.get("status").asString()).isEqualTo("CANCELLED"));
    }

    @Test
    void editsPublishedEventAndShowsItInTheShowcase() {
        EventDraft draft = new EventDraft();
        String id = createPublished(draft);

        HttpResponse<String> response = owner.putJson(pathOf(id),
                draft.with("priceCents", 15000).with("capacity", 12).json());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(Json.body(response).get("status").asString()).isEqualTo("PUBLISHED");
        assertThat(owner.get(pathOf(id)).body()).isEqualTo(response.body());
        assertThat(showcase()).filteredOn(event -> event.get("id").asString().equals(id)).singleElement()
                .satisfies(event -> {
                    assertThat(event.get("priceCents").asInt()).isEqualTo(15000);
                    assertThat(event.get("availableSeats").asInt()).isEqualTo(12);
                });
    }

    @Test
    void rejectedEditKeepsPreviousData() {
        String id = create(new EventDraft());
        Map<String, Object> before = row(id);

        for (Map.Entry<String, Object> invalid : Map.<String, Object>of("startsAt", EventDraft.inDays(-1),
                "capacity", 0, "priceCents", 0, "name", "", "venue", "").entrySet()) {
            HttpResponse<String> response = owner.putJson(pathOf(id),
                    new EventDraft().with(invalid.getKey(), invalid.getValue()).json());

            assertThat(response.statusCode()).isEqualTo(422);
            assertThat(Json.body(response).get("fields").valueStream().map(field -> field.get("field").asString()))
                    .containsExactly(invalid.getKey());
        }

        assertThat(row(id)).isEqualTo(before);
    }

    @Test
    void publishesAndRepeatsWithoutChange() {
        String id = create(new EventDraft());
        assertThat(idsOf(showcase())).doesNotContain(id);

        HttpResponse<String> first = owner.post(publicationOf(id));
        HttpResponse<String> second = owner.post(publicationOf(id));

        assertThat(first.statusCode()).isEqualTo(200);
        assertThat(Json.body(first).get("status").asString()).isEqualTo("PUBLISHED");
        assertThat(second.statusCode()).isEqualTo(200);
        assertThat(second.body()).isEqualTo(first.body());
        assertThat(idsOf(showcase())).contains(id);
    }

    @Test
    void publishesDraftWhoseDateHasPassed() {
        String id = create(new EventDraft());
        moveToYesterday(id);

        HttpResponse<String> response = owner.post(publicationOf(id));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(Json.body(response).get("status").asString()).isEqualTo("PUBLISHED");
    }

    @Test
    void cancelledEventRefusesEditAndPublish() {
        String id = createPublished(new EventDraft());
        cancelInDatabase(id);
        Map<String, Object> before = row(id);

        for (HttpResponse<String> response : List.of(
                owner.putJson(pathOf(id), new EventDraft().json()),
                owner.putJson(pathOf(id), "{}"),
                owner.post(publicationOf(id)))) {
            assertThat(response.statusCode()).isEqualTo(409);
            assertThat(response.body()).isEqualTo("{\"error\":\"event_cancelled\"}");
        }

        assertThat(row(id)).isEqualTo(before);
    }

    private void assertRejected(EventDraft draft, String field, String code) {
        HttpResponse<String> response = owner.postJson(ORGANIZER_EVENTS, draft.json());

        assertThat(response.statusCode()).as(draft.json()).isEqualTo(422);
        assertThat(response.body()).isEqualTo("{\"error\":\"invalid_request\",\"fields\":[{\"field\":\"" + field
                + "\",\"code\":\"" + code + "\"}]}");
    }

    private List<JsonNode> ownEvents() {
        return Json.body(owner.get(ORGANIZER_EVENTS)).valueStream().toList();
    }
}
