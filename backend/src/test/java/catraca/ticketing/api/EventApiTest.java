package catraca.ticketing.api;

import static catraca.support.ApiClient.ORGANIZER_EVENTS;
import static catraca.support.ApiClient.SHOWCASE;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.awaitility.Awaitility;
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

    /** A participant registered just now, with no ticket. */
    ApiClient newParticipant() {
        ApiClient client = ApiClient.visitor(port);
        String email = "p" + UUID.randomUUID() + "@example.com";
        assertThat(client.postJson(ApiClient.ACCOUNTS, Json.registration("Pessoa nova", email, "senha")).statusCode())
                .isEqualTo(201);
        assertThat(client.login(email, "senha").statusCode()).isEqualTo(200);
        return client;
    }

    static HttpResponse<String> purchase(ApiClient buyer, String eventId, String lastFour) {
        return buyer.postJson(purchasesOf(eventId), cardJson("400000000000" + lastFour));
    }

    static String cardJson(String cardNumber) {
        return "{\"cardNumber\":\"" + cardNumber + "\"}";
    }

    static HttpResponse<String> partnerPurchase(ApiClient partner, String eventId, String lastFour) {
        return partner.postJsonWithoutCsrf(partnerPurchasesOf(eventId),
                purchaseJson("ana@example.com", "400000000000" + lastFour));
    }

    static String purchaseJson(String buyerEmail, String cardNumber) {
        return "{\"buyerEmail\":\"" + buyerEmail + "\",\"cardNumber\":\"" + cardNumber + "\"}";
    }

    static String partnerPurchasesOf(String eventId) {
        return ApiClient.PARTNER_EVENTS + "/" + eventId + "/purchases";
    }

    List<Map<String, Object>> ticketsOf(String eventId) {
        return db.sql("SELECT * FROM tickets WHERE event_id = ? ORDER BY created_at")
                .param(UUID.fromString(eventId)).query().listOfRows();
    }

    int availableSeats(String eventId) {
        return showcase().stream().filter(event -> event.get("id").asString().equals(eventId)).findAny().orElseThrow()
                .get("availableSeats").asInt();
    }

    /** Only the situation changes, without going through the cancellation of the product. */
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

    static String purchasesOf(String id) {
        return SHOWCASE + "/" + id + "/purchases";
    }

    static String publicationOf(String id) {
        return pathOf(id) + "/publication";
    }

    static String cancellationOf(String id) {
        return pathOf(id) + "/cancellation";
    }

    static String dashboardOf(String id) {
        return pathOf(id) + "/dashboard";
    }

    /** The numbers in the order in which the page shows them; the whole body is compared, so nothing else comes along. */
    void assertDashboard(String id, long confirmed, long pending, long checkIns, int availableSeats,
            long revenueCents, long refunded) {
        HttpResponse<String> response = owner.get(dashboardOf(id));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("""
                {"confirmed":%d,"pending":%d,"checkIns":%d,"availableSeats":%d,"revenueCents":%d,"refunded":%d}"""
                .formatted(confirmed, pending, checkIns, availableSeats, revenueCents, refunded));
    }

    /** The gates speed up the gateway, whose slowest answer then takes 4 seconds. */
    void waitForDashboard(String id, long confirmed, long pending, long checkIns, int availableSeats,
            long revenueCents, long refunded) {
        Awaitility.await().atMost(Duration.ofSeconds(10)).pollInterval(Duration.ofMillis(100)).untilAsserted(
                () -> assertDashboard(id, confirmed, pending, checkIns, availableSeats, revenueCents, refunded));
    }
}
