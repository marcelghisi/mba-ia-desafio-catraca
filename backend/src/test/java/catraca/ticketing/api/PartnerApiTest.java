package catraca.ticketing.api;

import static catraca.support.ApiClient.ORGANIZER_PROFILE;
import static catraca.support.ApiClient.PARTNER_EVENTS;
import static catraca.support.ApiClient.PARTNER_TICKETS;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.OutputCaptureExtension;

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
