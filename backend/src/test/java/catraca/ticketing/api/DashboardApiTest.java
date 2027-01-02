package catraca.ticketing.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import catraca.support.ApiClient;
import catraca.support.EventDraft;
import catraca.support.Json;
import catraca.support.StoredTicket;
import catraca.ticketing.domain.TicketCode;
import tools.jackson.databind.JsonNode;

/** Most of these tests only use actions of the product, so that the dashboard is checked where the features meet. */
class DashboardApiTest extends EventApiTest {

    ApiClient partner;

    @BeforeEach
    void openPartner() {
        partner = ApiClient.partner(port, "parceiro1");
    }

    @Test
    void showsTheSixNumbersAndNothingElse() {
        String event = createPublished(new EventDraft());
        ticket(event, "CONFIRMED", false, 10000);
        ticket(event, "CONFIRMED", false, 15000);
        ticket(event, "CONFIRMED", true, 8000);
        ticket(event, "PENDING", false, 7000);
        ticket(event, "DECLINED", false, 6000);

        assertDashboard(event, 3, 1, 1, 6, 33000, 0);
        assertDashboard(create(new EventDraft()), 0, 0, 0, 10, 0, 0);
    }

    @Test
    void dashboardIsOnlyForTheOwner() {
        String event = createPublished(new EventDraft());
        ticket(event, "CONFIRMED", false, 10000);

        for (String asked : List.of(event, UUID.randomUUID().toString(), "nem-uuid")) {
            assertRefused(loggedAs("organizador2").get(dashboardOf(asked)), 404, "event_not_found");
            assertRefused(loggedAs("participante1").get(dashboardOf(asked)), 403, "forbidden");
            assertRefused(visitor.get(dashboardOf(asked)), 401, "unauthenticated");
        }
        assertRefused(owner.get(dashboardOf(UUID.randomUUID().toString())), 404, "event_not_found");
        assertRefused(owner.get(dashboardOf("nem-uuid")), 404, "event_not_found");
    }

    @Test
    void bothChannelsAddUpWithThePriceOfEachPurchase() {
        EventDraft draft = new EventDraft().with("capacity", 3);
        String event = createPublished(draft);
        assertThat(purchase(newParticipant(), event, "0001").statusCode()).isEqualTo(201);
        buyAsPartner(event, "0001");
        waitForDashboard(event, 2, 0, 0, 1, 20000, 0);

        edit(event, draft.with("priceCents", 15000));
        assertDashboard(event, 2, 0, 0, 1, 20000, 0);
        buyAsPartner(event, "0001");

        waitForDashboard(event, 3, 0, 0, 0, 35000, 0);
    }

    /** Uses the slowest card, so that the ticket is still pending when the dashboard is read. */
    @Test
    void pendingHoldsSeatAndDeclinedGivesItBack() {
        String event = createPublished(new EventDraft());

        buyAsPartner(event, "0004");

        assertDashboard(event, 0, 1, 0, 9, 0, 0);
        waitForDashboard(event, 0, 0, 0, 10, 0, 0);
    }

    @Test
    void editingChangesSeatsButNotRevenue() {
        EventDraft draft = new EventDraft();
        String event = createPublished(draft);
        buyAsPartner(event, "0001");
        waitForDashboard(event, 1, 0, 0, 9, 10000, 0);

        edit(event, draft.with("capacity", 12).with("priceCents", 20000));

        assertDashboard(event, 1, 0, 0, 11, 10000, 0);
    }

    @Test
    void realCheckInCountsOnce() {
        String event = createPublished(new EventDraft());
        String code = buyAsPartner(event, "0001").get("code").asString();
        buyAsPartner(event, "0001");
        waitForDashboard(event, 2, 0, 0, 8, 20000, 0);

        assertCheckIn(event, code, "ADMITTED");
        assertDashboard(event, 2, 0, 1, 8, 20000, 0);

        assertCheckIn(event, code, "ALREADY_USED");
        assertDashboard(event, 2, 0, 1, 8, 20000, 0);
    }

    @Test
    void realCancellationClearsTheDashboard() {
        String event = createPublished(new EventDraft());
        String code = buyAsPartner(event, "0001").get("code").asString();
        buyAsPartner(event, "0001");
        waitForDashboard(event, 2, 0, 0, 8, 20000, 0);
        assertCheckIn(event, code, "ADMITTED");
        String pending = buyAsPartner(event, "0003").get("ticketId").asString();
        assertDashboard(event, 2, 1, 1, 7, 20000, 0);

        assertThat(owner.post(cancellationOf(event)).statusCode()).isEqualTo(200);

        assertDashboard(event, 0, 0, 0, 0, 0, 2);
        makeAnswerOverdue(pending);
        Awaitility.await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(3))
                .untilAsserted(() -> assertDashboard(event, 0, 0, 0, 0, 0, 2));
    }

    @Test
    void partnerSeesCheckInAndCancellation() {
        String event = createPublished(new EventDraft());
        JsonNode confirmed = buyAsPartner(event, "0001");
        waitForDashboard(event, 1, 0, 0, 9, 10000, 0);
        assertTicket(confirmed, "confirmed", false);

        assertCheckIn(event, confirmed.get("code").asString(), "ADMITTED");
        assertTicket(confirmed, "confirmed", true);

        JsonNode pending = buyAsPartner(event, "0003");
        assertThat(partnerListing()).contains(event);
        assertThat(owner.post(cancellationOf(event)).statusCode()).isEqualTo(200);

        assertTicket(confirmed, "refunded", true);
        assertTicket(pending, "cancelled", false);
        assertThat(partnerListing()).doesNotContain(event);
        assertRefused(partnerPurchase(partner, event, "0001"), 404, "event_not_available");
        assertCheckIn(event, confirmed.get("code").asString(), "EVENT_CANCELLED");
    }

    private JsonNode buyAsPartner(String event, String lastFour) {
        HttpResponse<String> response = partnerPurchase(partner, event, lastFour);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(202);
        return Json.body(response);
    }

    private void edit(String event, EventDraft draft) {
        assertThat(owner.putJson(pathOf(event), draft.json()).statusCode()).isEqualTo(200);
    }

    private void assertCheckIn(String event, String code, String result) {
        HttpResponse<String> response = owner.postJson(pathOf(event) + "/check-ins", "{\"code\":\"" + code + "\"}");
        assertThat(response.body()).isEqualTo("{\"result\":\"" + result + "\"}");
    }

    private void assertTicket(JsonNode bought, String status, boolean checkedIn) {
        JsonNode ticket = Json.body(partner.get(ApiClient.PARTNER_TICKETS + "/" + bought.get("ticketId").asString()));
        assertThat(ticket.get("status").asString()).isEqualTo(status);
        assertThat(ticket.get("checkedIn").asBoolean()).isEqualTo(checkedIn);
    }

    private List<String> partnerListing() {
        return idsOf(Json.body(partner.get(ApiClient.PARTNER_EVENTS)).valueStream().toList());
    }

    /** As if the gateway had answered right after the cancellation, without waiting for the slow card. */
    private void makeAnswerOverdue(String ticketId) {
        db.sql("UPDATE tickets SET gateway_answer_at = now() - interval '1 second' WHERE id = ?")
                .param(UUID.fromString(ticketId)).update();
    }

    private void ticket(String event, String status, boolean checkedIn, long pricePaidCents) {
        StoredTicket.add(db, UUID.fromString(event), TicketCode.draw().value(), status, checkedIn, pricePaidCents);
    }

    private static void assertRefused(HttpResponse<String> response, int status, String error) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).isEqualTo("{\"error\":\"" + error + "\"}");
    }
}
