package catraca.ticketing.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import catraca.support.EventDraft;
import catraca.support.StoredTicket;
import catraca.ticketing.domain.TicketCode;

class DashboardApiTest extends EventApiTest {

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

    private void ticket(String event, String status, boolean checkedIn, long pricePaidCents) {
        StoredTicket.add(db, UUID.fromString(event), TicketCode.draw().value(), status, checkedIn, pricePaidCents);
    }

    private static void assertRefused(HttpResponse<String> response, int status, String error) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).isEqualTo("{\"error\":\"" + error + "\"}");
    }
}
