package catraca.ticketing.api;

import static catraca.support.ApiClient.TICKETS;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import catraca.support.ApiClient;
import catraca.support.EventDraft;
import catraca.support.Json;
import tools.jackson.databind.JsonNode;

@ExtendWith(OutputCaptureExtension.class)
class PurchaseApiTest extends EventApiTest {

    ApiClient participant;
    EventDraft draft;
    String id;

    @BeforeEach
    void eventOnSale() {
        participant = newParticipant();
        draft = new EventDraft();
        id = createPublished(draft);
    }

    @Test
    void purchaseAnswersWithPendingTicketAndTakesTheSeat() {
        HttpResponse<String> response = purchase(participant, id, "0003");

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode ticket = Json.body(response);
        assertThat(ticket.propertyNames()).containsExactlyInAnyOrder("id", "eventName", "status", "code");
        assertThat(ticket.get("eventName").asString()).isEqualTo(draft.name());
        assertThat(ticket.get("status").asString()).isEqualTo("PENDING");
        assertThat(ticket.get("code").asString()).hasSize(8);
        assertThat(Json.body(participant.get(TICKETS)).valueStream()).containsExactly(ticket);
        assertThat(availableSeats(id)).isEqualTo(9);
        assertThat(ticketsOf(id)).singleElement().satisfies(row -> {
            assertThat(row.get("price_paid_cents")).isEqualTo(10000L);
            assertThat(row.get("checked_in")).isEqualTo(false);
        });
    }

    @Test
    void cardNumberStaysOutOfTheDatabaseAndOfTheLog(CapturedOutput output) {
        participant.postJson(purchasesOf(id), cardJson("4111222233330001"));
        participant.postJson(purchasesOf(id), cardJson("411122223333000"));

        assertThat(ticketsOf(id)).hasSize(1).first().asString().doesNotContain("411122223333");
        assertThat(output).contains("Ticket purchased").doesNotContain("411122223333");
    }

    @Test
    void refusalsCreateNoTicket() {
        for (String json : List.of(cardJson("400000000000001"), cardJson("40000000000000001"),
                cardJson("400000000000000a"), cardJson("4000 0000 0000 0001"), "{\"cardNumber\":4000000000000001}")) {
            assertInvalidCard(participant.postJson(purchasesOf(id), json), "malformed");
        }
        assertInvalidCard(participant.postJson(purchasesOf(id), cardJson("")), "required");
        assertInvalidCard(participant.postJson(purchasesOf(id), "{}"), "required");
        for (String unreadable : List.of("", "{", "[]", "null")) {
            assertThat(participant.postJson(purchasesOf(id), unreadable).statusCode()).isEqualTo(422);
        }

        assertRefused(purchase(visitor, id, "0001"), 401, "unauthenticated");
        assertRefused(visitor.get(TICKETS), 401, "unauthenticated");
        assertRefused(purchase(owner, id, "0001"), 403, "forbidden");
        assertRefused(owner.get(TICKETS), 403, "forbidden");
        assertRefused(participant.postJsonWithoutCsrf(purchasesOf(id), cardJson("4000000000000001")), 403,
                "forbidden");

        assertThat(ticketsOf(id)).isEmpty();
        assertThat(availableSeats(id)).isEqualTo(10);
    }

    @Test
    void sellsOnlyEventsOnSale() {
        String unpublished = create(new EventDraft());
        String cancelled = createPublished(new EventDraft());
        cancelInDatabase(cancelled);

        for (String asked : List.of(unpublished, cancelled, UUID.randomUUID().toString(), "nem-uuid")) {
            assertRefused(purchase(participant, asked, "0001"), 404, "event_not_available");
        }

        assertThat(ticketsOf(unpublished)).isEmpty();
        assertThat(ticketsOf(cancelled)).isEmpty();
    }

    @Test
    void checksCardThenEventThenSeat() {
        String full = createPublished(new EventDraft().with("capacity", 1));
        assertThat(purchase(participant, full, "0003").statusCode()).isEqualTo(201);

        assertInvalidCard(participant.postJson(purchasesOf(full), cardJson("123")), "malformed");
        assertInvalidCard(participant.postJson(purchasesOf("nem-uuid"), cardJson("123")), "malformed");
        assertRefused(purchase(participant, full, "0001"), 409, "sold_out");
        cancelInDatabase(full);
        assertRefused(purchase(participant, full, "0001"), 404, "event_not_available");
        assertThat(ticketsOf(full)).hasSize(1);
    }

    @Test
    void capacityFollowsTheSeatsTaken() {
        EventDraft two = new EventDraft().with("capacity", 2);
        String event = createPublished(two);
        purchase(participant, event, "0003");
        purchase(participant, event, "0003");

        HttpResponse<String> reduction = owner.putJson(pathOf(event), two.with("capacity", 1).json());
        assertThat(reduction.statusCode()).isEqualTo(422);
        assertThat(reduction.body()).contains("{\"field\":\"capacity\",\"code\":\"below_occupied\"}");
        assertThat(row(event).get("capacity")).isEqualTo(2);

        assertThat(owner.putJson(pathOf(event), two.with("capacity", 3).json()).statusCode()).isEqualTo(200);
        assertThat(purchase(participant, event, "0003").statusCode()).isEqualTo(201);
        assertRefused(purchase(participant, event, "0003"), 409, "sold_out");
    }

    @Test
    void listsOnlyOwnTickets() {
        ApiClient other = newParticipant();
        String mine = codeOf(purchase(participant, id, "0003"));
        String others = codeOf(purchase(other, id, "0003"));
        String latest = codeOf(purchase(participant, id, "0003"));

        assertThat(codes(participant)).containsExactly(latest, mine);
        assertThat(codes(other)).containsExactly(others);
        assertThat(newParticipant().get(TICKETS).body()).isEqualTo("[]");
    }

    @Test
    void declinedPurchaseReleasesSeat() {
        String single = createPublished(new EventDraft().with("capacity", 1));
        purchase(participant, single, "0004");
        assertThat(availableSeats(single)).isZero();
        assertRefused(purchase(participant, single, "0001"), 409, "sold_out");

        waitForStatus("DECLINED");

        assertThat(availableSeats(single)).isEqualTo(1);
        assertThat(purchase(participant, single, "0001").statusCode()).isEqualTo(201);
        waitForStatus("CONFIRMED");
        assertThat(availableSeats(single)).isZero();
    }

    /** Of the latest purchase. The gates speed up the gateway, whose slowest answer then takes 3.8 seconds. */
    private void waitForStatus(String status) {
        Awaitility.await().atMost(Duration.ofSeconds(10)).pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> assertThat(Json.body(participant.get(TICKETS)).get(0).get("status").asString())
                        .isEqualTo(status));
    }

    private static void assertInvalidCard(HttpResponse<String> response, String code) {
        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(response.body()).isEqualTo(
                "{\"error\":\"invalid_request\",\"fields\":[{\"field\":\"cardNumber\",\"code\":\"" + code + "\"}]}");
    }

    private static void assertRefused(HttpResponse<String> response, int status, String error) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).isEqualTo("{\"error\":\"" + error + "\"}");
    }

    private static String codeOf(HttpResponse<String> purchase) {
        assertThat(purchase.statusCode()).isEqualTo(201);
        return Json.body(purchase).get("code").asString();
    }

    private static List<String> codes(ApiClient client) {
        return Json.body(client.get(TICKETS)).valueStream().map(ticket -> ticket.get("code").asString()).toList();
    }
}
