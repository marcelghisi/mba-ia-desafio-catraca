package catraca.ticketing.api;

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
import catraca.ticketing.domain.TicketCode;
import tools.jackson.databind.JsonNode;

class CancelEventApiTest extends EventApiTest {

    EventDraft draft;
    String id;

    @BeforeEach
    void eventOnSale() {
        draft = new EventDraft();
        id = createPublished(draft);
    }

    @Test
    void cancelledEventLeavesTheShowcaseAndStopsSelling() {
        JsonNode before = Json.body(owner.get(pathOf(id)));
        assertThat(idsOf(showcase())).contains(id);

        HttpResponse<String> response = owner.post(cancellationOf(id));

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode cancelled = Json.body(response);
        assertThat(cancelled.get("status").asString()).isEqualTo("CANCELLED");
        for (String field : List.of("id", "name", "startsAt", "venue", "capacity", "priceCents")) {
            assertThat(cancelled.get(field)).as(field).isEqualTo(before.get(field));
        }
        assertThat(Json.body(owner.get(pathOf(id)))).isEqualTo(cancelled);
        assertThat(idsOf(showcase())).doesNotContain(id);
        assertRefused(purchase(newParticipant(), id, "0001"), 404, "event_not_available");
        assertThat(ticketsOf(id)).isEmpty();
    }

    @Test
    void ticketsHaveChangedWhenTheAnswerArrives() {
        ticket("CONFIRMED");
        ticket("PENDING");
        ticket("DECLINED");

        assertThat(owner.post(cancellationOf(id)).statusCode()).isEqualTo(200);

        assertThat(statuses()).containsExactlyInAnyOrder("REFUNDED", "CANCELLED", "DECLINED");
    }

    @Test
    void cancelledEventRefusesEveryChange() {
        assertThat(owner.post(cancellationOf(id)).statusCode()).isEqualTo(200);
        Map<String, Object> before = row(id);

        String edition = draft.with("name", "Outro nome").with("priceCents", 500).with("capacity", 99).json();
        assertRefused(owner.putJson(pathOf(id), edition), 409, "event_cancelled");
        assertRefused(owner.post(publicationOf(id)), 409, "event_cancelled");
        assertRefused(owner.post(cancellationOf(id)), 409, "event_cancelled");

        assertThat(row(id)).isEqualTo(before);
    }

    @Test
    void draftCannotBeCancelled() {
        String unpublished = create(new EventDraft());
        Map<String, Object> before = row(unpublished);

        assertRefused(owner.post(cancellationOf(unpublished)), 409, "event_not_published");

        assertThat(row(unpublished)).isEqualTo(before).containsEntry("status", "DRAFT");
    }

    @Test
    void cancellationByOthersIsRefused() {
        ticket("CONFIRMED");
        ticket("PENDING");
        Map<String, Object> before = row(id);
        ApiClient other = loggedAs("organizador2");

        assertRefused(other.post(cancellationOf(id)), 404, "event_not_found");
        assertRefused(loggedAs("participante1").post(cancellationOf(id)), 403, "forbidden");
        assertRefused(visitor.post(cancellationOf(id)), 401, "unauthenticated");

        assertThat(row(id)).isEqualTo(before).containsEntry("status", "PUBLISHED");
        assertThat(statuses()).containsExactlyInAnyOrder("CONFIRMED", "PENDING");
    }

    @Test
    void someoneElsesEventGetsSameAnswerAsUnknownEvent() {
        String cancelledByOwner = createPublished(new EventDraft());
        assertThat(owner.post(cancellationOf(cancelledByOwner)).statusCode()).isEqualTo(200);
        String unpublished = create(new EventDraft());
        ApiClient other = loggedAs("organizador2");

        for (String asked : List.of(cancelledByOwner, unpublished, UUID.randomUUID().toString(), "nem-uuid")) {
            assertRefused(other.post(cancellationOf(asked)), 404, "event_not_found");
        }
    }

    /** The answer of the gateway is far away, so that the loop does not change the ticket during the test. */
    private void ticket(String status) {
        db.sql("""
                INSERT INTO tickets (id, event_id, buyer_account_id, code, status, price_paid_cents, gateway_answer,
                                     gateway_answer_at)
                SELECT ?, ?, id, ?, ?, 10000, 'CONFIRMED', now() + interval '1 day'
                FROM accounts WHERE email = 'participante1@example.com'
                """)
                .params(UUID.randomUUID(), UUID.fromString(id), TicketCode.draw().value(), status)
                .update();
    }

    private List<Object> statuses() {
        return ticketsOf(id).stream().map(ticket -> ticket.get("status")).toList();
    }

    private static void assertRefused(HttpResponse<String> response, int status, String error) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(response.body()).isEqualTo("{\"error\":\"" + error + "\"}");
    }
}
