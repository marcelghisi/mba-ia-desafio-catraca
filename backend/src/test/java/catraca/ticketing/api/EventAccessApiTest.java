package catraca.ticketing.api;

import static catraca.support.ApiClient.ORGANIZER_EVENTS;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import catraca.support.ApiClient;
import catraca.support.EventDraft;
import catraca.support.Json;

class EventAccessApiTest extends EventApiTest {

    private static final String NOT_FOUND = "{\"error\":\"event_not_found\"}";

    EventDraft draft;
    String id;

    @BeforeEach
    void someoneElsesEvent() {
        draft = new EventDraft();
        id = create(draft);
    }

    @Test
    void listsOnlyOwnEvents() {
        ApiClient other = loggedAs("organizador2");
        HttpResponse<String> created = other.postJson(ORGANIZER_EVENTS, new EventDraft().json());
        String othersId = Json.body(created).get("id").asString();

        assertThat(idsOf(Json.body(owner.get(ORGANIZER_EVENTS)).valueStream().toList()))
                .contains(id).doesNotContain(othersId);
        assertThat(idsOf(Json.body(other.get(ORGANIZER_EVENTS)).valueStream().toList()))
                .contains(othersId).doesNotContain(id);
    }

    @Test
    void otherOrganizerGetsSameAnswerAsUnknownEvent() {
        ApiClient other = loggedAs("organizador2");

        for (String asked : List.of(id, UUID.randomUUID().toString(), "nem-uuid")) {
            HttpResponse<String> response = other.get(pathOf(asked));
            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(response.body()).isEqualTo(NOT_FOUND);
        }
    }

    @Test
    void restrictedToOrganizers() {
        HttpResponse<String> participant = loggedAs("participante1").get(pathOf(id));
        assertThat(participant.statusCode()).isEqualTo(403);
        assertThat(participant.body()).isEqualTo("{\"error\":\"forbidden\"}");

        HttpResponse<String> nobody = visitor.get(pathOf(id));
        assertThat(nobody.statusCode()).isEqualTo(401);
        assertThat(nobody.body()).isEqualTo("{\"error\":\"unauthenticated\"}");
    }

    @Test
    void mutationsByOthersAreRefused() {
        Map<String, Object> before = row(id);

        Map.of(loggedAs("organizador2"), 404, loggedAs("participante1"), 403, visitor, 401).forEach((who, status) -> {
            assertThat(who.putJson(pathOf(id), new EventDraft().json()).statusCode()).isEqualTo(status);
            assertThat(who.post(publicationOf(id)).statusCode()).isEqualTo(status);
        });

        assertThat(row(id)).isEqualTo(before);
    }

    @Test
    void invalidBodyOnForeignEventStillAnswersNotFound() {
        HttpResponse<String> response = loggedAs("organizador2").putJson(pathOf(id), draft.with("capacity", 0).json());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).isEqualTo(NOT_FOUND);
    }
}
