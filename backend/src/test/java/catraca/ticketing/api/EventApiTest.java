package catraca.ticketing.api;

import static catraca.support.ApiClient.ORGANIZER_EVENTS;
import static catraca.support.ApiClient.SHOWCASE;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

import catraca.support.ApiClient;
import catraca.support.EventDraft;
import catraca.support.Json;
import tools.jackson.databind.JsonNode;

/** What the tests of this API have in common: who is logged in and how each event gets to its situation. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
abstract class EventApiTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient db;

    ApiClient visitor;
    ApiClient owner;

    @BeforeEach
    void openSessions() {
        visitor = ApiClient.visitor(port);
        owner = loggedAs("organizador1");
    }

    ApiClient loggedAs(String seeded) {
        ApiClient client = ApiClient.visitor(port);
        assertThat(client.login(seeded + "@example.com", seeded).statusCode()).isEqualTo(200);
        return client;
    }

    String create(EventDraft draft) {
        HttpResponse<String> response = owner.postJson(ORGANIZER_EVENTS, draft.json());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return Json.body(response).get("id").asString();
    }

    String createPublished(EventDraft draft) {
        String id = create(draft);
        assertThat(owner.post(publicationOf(id)).statusCode()).isEqualTo(200);
        return id;
    }

    /** No action of the product cancels an event yet. */
    void cancelInDatabase(String id) {
        db.sql("UPDATE events SET status = 'CANCELLED' WHERE id = ?").param(UUID.fromString(id)).update();
    }

    /** No action of the product accepts a date in the past. */
    void moveToYesterday(String id) {
        db.sql("UPDATE events SET starts_at = now() - interval '1 day' WHERE id = ?")
                .param(UUID.fromString(id)).update();
    }

    Map<String, Object> row(String id) {
        return db.sql("SELECT * FROM events WHERE id = ?").param(UUID.fromString(id)).query().singleRow();
    }

    List<JsonNode> showcase() {
        HttpResponse<String> response = visitor.get(SHOWCASE);
        assertThat(response.statusCode()).isEqualTo(200);
        return Json.body(response).valueStream().toList();
    }

    static List<String> idsOf(List<JsonNode> events) {
        return events.stream().map(event -> event.get("id").asString()).toList();
    }

    static String pathOf(String id) {
        return ORGANIZER_EVENTS + "/" + id;
    }

    static String publicationOf(String id) {
        return pathOf(id) + "/publication";
    }
}
