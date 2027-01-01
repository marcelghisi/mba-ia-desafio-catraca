package catraca.ticketing.api;

import static catraca.support.ApiClient.ORGANIZER_PROFILE;
import static catraca.support.ApiClient.PARTNER_EVENTS;
import static catraca.support.ApiClient.PARTNER_TICKETS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;

import catraca.support.ApiClient;
import catraca.support.EventDraft;
import catraca.support.Json;
import tools.jackson.databind.JsonNode;

@ExtendWith(OutputCaptureExtension.class)
class PartnerApiTest extends EventApiTest {

    ApiClient partner;

    @BeforeEach
    void openPartner() {
        partner = ApiClient.partner(port, "parceiro1");
    }

    @Test
    void everyRouteRequiresTheKey() throws Exception {
        String event = createPublished(new EventDraft());

        for (ApiClient stranger : List.of(new ApiClient(port), ApiClient.partner(port, "chave-errada"),
                ApiClient.partner(port, ""), owner, newParticipant())) {
            assertRefused(stranger.get(PARTNER_EVENTS), 401, "unauthorized");
            assertRefused(partnerPurchase(stranger, event, "0001"), 401, "unauthorized");
            assertRefused(stranger.get(PARTNER_TICKETS + "/" + UUID.randomUUID()), 401, "unauthorized");
        }
        assertRefused(owner.postJson(partnerPurchasesOf(event), purchaseJson("ana@example.com", "4000000000000001")),
                401, "unauthorized");

        // Not in the contract, so the client that checks it cannot ask for it.
        assertRefused(getUndeclared("/api/partner/inexistente", "chave-errada"), 401, "unauthorized");
        assertRefused(getUndeclared("/api/partner/inexistente", "parceiro1"), 404, "not_found");

        assertThat(ticketsOf(event)).isEmpty();
    }

    @Test
    void keyIsCheckedBeforeEverythingElse() {
        ApiClient stranger = new ApiClient(port);

        for (String body : List.of("{}", "{", "")) {
            assertRefused(stranger.postJsonWithoutCsrf(partnerPurchasesOf("nem-uuid"), body), 401, "unauthorized");
        }
        assertRefused(stranger.get(PARTNER_TICKETS + "/nem-uuid"), 401, "unauthorized");
    }

    @Test
    void interfaceStillNeedsSessionAndCsrf() {
        assertRefused(partner.get(ORGANIZER_PROFILE), 401, "unauthenticated");
        assertRefused(partner.get(ApiClient.TICKETS), 401, "unauthenticated");
        assertRefused(partner.postJsonWithoutCsrf(ApiClient.ACCOUNTS,
                Json.registration("Ana", "ana@example.com", "senha")), 403, "forbidden");
    }

    @Test
    void listsOnlyEventsOnSale() {
        EventDraft draft = new EventDraft();
        String published = createPublished(draft);
        String unpublished = create(new EventDraft());
        String cancelled = createPublished(new EventDraft());
        cancelInDatabase(cancelled);

        assertThat(idsOf(listing())).contains(published).doesNotContain(unpublished, cancelled);
        JsonNode event = listed(published);
        assertThat(event.propertyNames())
                .containsExactlyInAnyOrder("id", "name", "startsAt", "priceCents", "availableSeats");
        assertThat(event.get("name").asString()).isEqualTo(draft.name());
        assertThat(event.get("startsAt").asString()).isEqualTo(EventDraft.inDays(30) + ":00-03:00");
        assertThat(event.get("priceCents").asInt()).isEqualTo(10000);
        assertThat(event.get("availableSeats").asInt()).isEqualTo(10);
    }

    @Test
    void listingFollowsPriceCapacityAndSeats() {
        EventDraft draft = new EventDraft();
        String id = createPublished(draft);
        assertThat(purchase(newParticipant(), id, "0003").statusCode()).isEqualTo(201);
        assertThat(listed(id).get("availableSeats").asInt()).isEqualTo(9);

        owner.putJson(pathOf(id), draft.with("priceCents", 15000).with("capacity", 12).json());

        assertThat(listed(id).get("priceCents").asInt()).isEqualTo(15000);
        assertThat(listed(id).get("availableSeats").asInt()).isEqualTo(11);
    }

    @Test
    void purchaseAnswersPendingWithoutCsrfOrCookies() {
        String id = createPublished(new EventDraft());

        HttpResponse<String> response = partnerPurchase(partner, id, "0003");

        assertThat(response.statusCode()).isEqualTo(202);
        assertThat(response.headers().allValues("set-cookie")).isEmpty();
        JsonNode bought = Json.body(response);
        assertThat(bought.propertyNames()).containsExactlyInAnyOrder("ticketId", "code", "status");
        assertThat(bought.get("status").asString()).isEqualTo("pending");
        assertThat(bought.get("code").asString()).hasSize(8);
        assertThat(listed(id).get("availableSeats").asInt()).isEqualTo(9);

        JsonNode ticket = ticket(bought.get("ticketId").asString());
        assertThat(ticket.propertyNames())
                .containsExactlyInAnyOrder("ticketId", "code", "eventId", "status", "checkedIn");
        assertThat(ticket.get("ticketId")).isEqualTo(bought.get("ticketId"));
        assertThat(ticket.get("code")).isEqualTo(bought.get("code"));
        assertThat(ticket.get("eventId").asString()).isEqualTo(id);
        assertThat(ticket.get("status").asString()).isEqualTo("pending");
        assertThat(ticket.get("checkedIn").isBoolean()).isTrue();
        assertThat(ticket.get("checkedIn").asBoolean()).isFalse();
    }

    @Test
    void partnerTicketHasEmailAndNoAccount() {
        ApiClient participant = loggedAs("participante1");
        List<String> ownTickets = codesOf(participant);
        String id = createPublished(new EventDraft());

        HttpResponse<String> response = partner.postJsonWithoutCsrf(partnerPurchasesOf(id),
                purchaseJson(" Participante1@Example.com ", "4000000000000001"));

        assertThat(response.statusCode()).isEqualTo(202);
        assertThat(ticketsOf(id)).singleElement().satisfies(row -> {
            assertThat(row.get("buyer_email")).isEqualTo("participante1@example.com");
            assertThat(row.get("buyer_account_id")).isNull();
            assertThat(row.get("price_paid_cents")).isEqualTo(10000L);
        });
        assertThat(codesOf(participant)).isEqualTo(ownTickets);
        for (String buyer : List.of("buyer_email = NULL",
                "buyer_account_id = (SELECT id FROM accounts WHERE email = 'participante1@example.com')")) {
            assertThatExceptionOfType(DataIntegrityViolationException.class).as(buyer)
                    .isThrownBy(() -> db.sql("UPDATE tickets SET " + buyer + " WHERE event_id = ?")
                            .param(UUID.fromString(id)).update())
                    .withMessageContaining("ck_tickets_buyer");
        }
    }

    @Test
    void invalidBodiesAnswerWithTheBriefErrorOnly() {
        String id = createPublished(new EventDraft());
        String card = "4000000000000001";

        for (String body : List.of("{}", "{\"buyerEmail\":\"ana@example.com\"}", cardJson(card),
                purchaseJson("ana", card), purchaseJson("ana@", card), purchaseJson("@example.com", card),
                purchaseJson("ana@exemplo", card), purchaseJson("", card),
                "{\"buyerEmail\":42,\"cardNumber\":\"" + card + "\"}",
                "{\"buyerEmail\":{},\"cardNumber\":\"" + card + "\"}",
                "{\"buyerEmail\":\"ana@example.com\",\"cardNumber\":" + card + "}",
                purchaseJson("ana@example.com", "123"), purchaseJson("ana@example.com", card + "1"),
                purchaseJson("ana@example.com", "400000000000000a"), purchaseJson("ana@example.com", ""),
                "", "{", "null", "[]", "[{}]", "\"\"", "\"texto\"", "42", "true")) {
            assertInvalid(partner.postJsonWithoutCsrf(partnerPurchasesOf(id), body), body);
        }
        String valid = purchaseJson("ana@example.com", card);
        for (String contentType : new String[] {null, "text/plain", "application/x-www-form-urlencoded", "nada"}) {
            assertInvalid(partner.postWithoutCsrf(partnerPurchasesOf(id), contentType, valid), contentType);
        }
        assertInvalid(partner.postWithoutCsrf(partnerPurchasesOf(id), null, null), "no body at all");

        assertThat(ticketsOf(id)).isEmpty();
    }

    @Test
    void checksBodyThenEventThenSeat() {
        String full = createPublished(new EventDraft().with("capacity", 1));
        assertThat(partnerPurchase(partner, full, "0003").statusCode()).isEqualTo(202);
        String invalid = purchaseJson("ana@example.com", "123");

        for (String event : List.of(full, UUID.randomUUID().toString(), "nem-uuid")) {
            assertInvalid(partner.postJsonWithoutCsrf(partnerPurchasesOf(event), invalid), event);
        }
        assertRefused(partnerPurchase(partner, full, "0001"), 409, "sold_out");
        cancelInDatabase(full);
        assertRefused(partnerPurchase(partner, full, "0001"), 404, "event_not_available");
        assertThat(ticketsOf(full)).hasSize(1);
    }

    @Test
    void refusesEventsNotOnSale() {
        String unpublished = create(new EventDraft());
        String cancelled = createPublished(new EventDraft());
        cancelInDatabase(cancelled);

        for (String event : List.of(unpublished, cancelled, UUID.randomUUID().toString(), "nem-uuid")) {
            assertRefused(partnerPurchase(partner, event, "0001"), 404, "event_not_available");
        }

        assertThat(ticketsOf(unpublished)).isEmpty();
        assertThat(ticketsOf(cancelled)).isEmpty();
    }

    @Test
    void showsEveryStatusWithTheBriefValue() {
        String event = createPublished(new EventDraft());

        for (String status : List.of("pending", "confirmed", "declined", "cancelled", "refunded")) {
            JsonNode ticket = ticket(ticketIn(event, status, false));
            assertThat(ticket.get("status").asString()).isEqualTo(status);
            assertThat(ticket.get("checkedIn").asBoolean()).isFalse();
        }
        JsonNode used = ticket(ticketIn(event, "confirmed", true));
        assertThat(used.get("status").asString()).isEqualTo("confirmed");
        assertThat(used.get("checkedIn").asBoolean()).isTrue();
    }

    @Test
    void findsTicketsOfAnyChannel() {
        String event = createPublished(new EventDraft());
        JsonNode bought = Json.body(purchase(newParticipant(), event, "0003"));

        JsonNode ticket = ticket(bought.get("id").asString());

        assertThat(ticket.get("code")).isEqualTo(bought.get("code"));
        assertThat(ticket.get("eventId").asString()).isEqualTo(event);
    }

    @Test
    void unknownTicketIsNotFound() {
        for (String id : List.of(UUID.randomUUID().toString(), "tkt_inexistente")) {
            assertRefused(partner.get(PARTNER_TICKETS + "/" + id), 404, "ticket_not_found");
        }
    }

    @Test
    void bothChannelsShareTheLastSeat() {
        ApiClient participant = newParticipant();
        String single = createPublished(new EventDraft().with("capacity", 1));
        String declined = Json.body(partnerPurchase(partner, single, "0004")).get("ticketId").asString();
        assertThat(availableSeats(single)).isZero();
        assertThat(listed(single).get("availableSeats").asInt()).isZero();
        assertRefused(purchase(participant, single, "0001"), 409, "sold_out");
        assertRefused(partnerPurchase(partner, single, "0001"), 409, "sold_out");

        waitForStatus(declined, "declined");

        assertThat(listed(single).get("availableSeats").asInt()).isEqualTo(1);
        HttpResponse<String> second = partnerPurchase(partner, single, "0001");
        assertThat(second.statusCode()).isEqualTo(202);
        waitForStatus(Json.body(second).get("ticketId").asString(), "confirmed");
        assertRefused(purchase(participant, single, "0001"), 409, "sold_out");
    }

    @Test
    void partnerDataStaysOutOfTheLog(CapturedOutput output) {
        String id = createPublished(new EventDraft());

        partner.postJsonWithoutCsrf(partnerPurchasesOf(id), purchaseJson("segredo@example.com", "4111222233330001"));
        partner.postJsonWithoutCsrf(partnerPurchasesOf(id), purchaseJson("segredo@example.com", "411122223333000"));
        partner.postJsonWithoutCsrf(partnerPurchasesOf(id), purchaseJson("segredo@exemplo", "4111222233330001"));
        ApiClient.partner(port, "chave-alheia").get(PARTNER_EVENTS);

        assertThat(output).contains("Ticket purchased", "Partner key refused")
                .doesNotContain("parceiro1", "chave-alheia", "segredo", "411122223333");
    }

    /** Bought for real and then moved in the database; the answer is put off so that a pending one stays that way. */
    private String ticketIn(String event, String status, boolean checkedIn) {
        String id = Json.body(partnerPurchase(partner, event, "0003")).get("ticketId").asString();
        db.sql("""
                UPDATE tickets SET status = ?, checked_in = ?, gateway_answer_at = now() + interval '1 hour'
                WHERE id = ?
                """)
                .params(status.toUpperCase(Locale.ROOT), checkedIn, UUID.fromString(id)).update();
        return id;
    }

    private JsonNode ticket(String id) {
        HttpResponse<String> response = partner.get(PARTNER_TICKETS + "/" + id);
        assertThat(response.statusCode()).isEqualTo(200);
        return Json.body(response);
    }

    /** The gates speed up the gateway, whose slowest answer then takes 4 seconds. */
    private void waitForStatus(String ticketId, String status) {
        Awaitility.await().atMost(Duration.ofSeconds(10)).pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> assertThat(ticket(ticketId).get("status").asString()).isEqualTo(status));
    }

    private static List<String> codesOf(ApiClient participant) {
        return Json.body(participant.get(ApiClient.TICKETS)).valueStream()
                .map(ticket -> ticket.get("code").asString()).toList();
    }

    private static void assertInvalid(HttpResponse<String> response, String sent) {
        assertThat(response.statusCode()).as(sent).isEqualTo(422);
        assertThat(response.body()).as(sent).isEqualTo("{\"error\":\"invalid_request\"}");
    }

    private List<JsonNode> listing() {
        HttpResponse<String> response = partner.get(PARTNER_EVENTS);
        assertThat(response.statusCode()).isEqualTo(200);
        return Json.body(response).valueStream().toList();
    }

    private JsonNode listed(String id) {
        return listing().stream().filter(event -> event.get("id").asString().equals(id)).findAny().orElseThrow();
    }

    private HttpResponse<String> getUndeclared(String path, String key) throws IOException, InterruptedException {
        try (HttpClient http = HttpClient.newHttpClient()) {
            return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .header("X-Api-Key", key).build(), BodyHandlers.ofString());
        }
    }

    private static void assertRefused(HttpResponse<String> response, int status, String error) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).isEqualTo("{\"error\":\"" + error + "\"}");
    }
}
