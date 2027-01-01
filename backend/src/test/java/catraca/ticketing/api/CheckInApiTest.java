package catraca.ticketing.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import catraca.support.ApiClient;
import catraca.support.EventDraft;
import catraca.support.StoredTicket;
import catraca.ticketing.domain.TicketCode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(OutputCaptureExtension.class)
class CheckInApiTest extends EventApiTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    String id;

    @BeforeEach
    void eventOnSale() {
        id = createPublished(new EventDraft());
    }

    @Test
    void marksTicketAndKeepsStatus() {
        StoredTicket ticket = confirmedIn(id);

        assertResult(checkIn(owner, id, ticket.code()), "ADMITTED");

        assertThat(ticket.row()).containsEntry("checked_in", true).containsEntry("status", "CONFIRMED");
        assertResult(checkIn(owner, id, ticket.code()), "ALREADY_USED");
    }

    @Test
    void acceptsLowerCaseAndSurroundingSpaces() {
        StoredTicket ticket = confirmedIn(id);

        assertResult(checkIn(owner, id, " " + ticket.code().toLowerCase() + " "), "ADMITTED");

        assertThat(ticket.checkedIn()).isTrue();
    }

    @Test
    void refusalsMarkNothing() {
        StoredTicket pending = in(id, "PENDING", false);
        StoredTicket declined = in(id, "DECLINED", false);
        StoredTicket used = in(id, "CONFIRMED", true);
        String cancelled = createPublished(new EventDraft());
        StoredTicket refunded = in(cancelled, "REFUNDED", false);
        StoredTicket refundedAfterUse = in(cancelled, "REFUNDED", true);
        cancelInDatabase(cancelled);
        List<Map<String, Object>> before = ticketsOf(id);
        List<Map<String, Object>> beforeInCancelled = ticketsOf(cancelled);

        assertResult(checkIn(owner, id, "ZZZZZZZZ"), "INVALID_TICKET");
        assertResult(checkIn(owner, id, pending.code()), "NOT_CONFIRMED");
        assertResult(checkIn(owner, id, declined.code()), "NOT_CONFIRMED");
        assertResult(checkIn(owner, id, used.code()), "ALREADY_USED");
        assertResult(checkIn(owner, cancelled, "ZZZZZZZZ"), "INVALID_TICKET");
        assertResult(checkIn(owner, cancelled, refunded.code()), "EVENT_CANCELLED");
        assertResult(checkIn(owner, cancelled, refundedAfterUse.code()), "EVENT_CANCELLED");

        assertThat(ticketsOf(id)).isEqualTo(before);
        assertThat(ticketsOf(cancelled)).isEqualTo(beforeInCancelled);
    }

    @Test
    void otherEventsTicketIsInvalid() {
        StoredTicket ticket = confirmedIn(createPublished(new EventDraft()));

        assertResult(checkIn(owner, id, ticket.code()), "INVALID_TICKET");

        assertThat(ticket.checkedIn()).isFalse();
    }

    @Test
    void unstorableCodeIsInvalid() {
        assertResult(checkIn(owner, id, "K7M2\0Q9X"), "INVALID_TICKET");
        assertResult(checkIn(owner, id, "K7M2Q9XA".repeat(1000)), "INVALID_TICKET");
    }

    @Test
    void refusesEmptyAndNonTextCodes() {
        for (String json : List.of("{\"code\":\"\"}", "{\"code\":\"   \"}", "{}", "{\"code\":null}")) {
            assertInvalidCode(owner.postJson(checkInsOf(id), json), "required");
        }
        assertInvalidCode(owner.postJson(checkInsOf(id), "{\"code\":12345678}"), "malformed");
        for (String unreadable : List.of("", "{", "[]", "null")) {
            assertThat(owner.postJson(checkInsOf(id), unreadable).statusCode()).isEqualTo(422);
        }
    }

    @Test
    void restrictedToTheOwner() {
        StoredTicket ticket = confirmedIn(id);

        assertRefused(checkIn(loggedAs("organizador2"), id, ticket.code()), 404, "event_not_found");
        assertRefused(checkIn(loggedAs("participante1"), id, ticket.code()), 403, "forbidden");
        assertRefused(checkIn(visitor, id, ticket.code()), 401, "unauthenticated");
        assertRefused(owner.postJsonWithoutCsrf(checkInsOf(id), json(ticket.code())), 403, "forbidden");

        assertThat(ticket.checkedIn()).isFalse();
    }

    @Test
    void foreignEventAnswersNotFoundEvenWithEmptyCode() {
        assertRefused(checkIn(loggedAs("organizador2"), id, ""), 404, "event_not_found");
        assertRefused(checkIn(owner, UUID.randomUUID().toString(), ""), 404, "event_not_found");
        assertRefused(checkIn(owner, "nem-uuid", ""), 404, "event_not_found");
    }

    @Test
    void simultaneousAttemptsAdmitExactlyOne() throws Exception {
        ApiClient otherSession = loggedAs("organizador1");

        try (ExecutorService doors = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < 10; round++) {
                StoredTicket ticket = confirmedIn(id);
                List<Callable<HttpResponse<String>>> attempts = List.of(
                        () -> checkIn(owner, id, ticket.code()), () -> checkIn(otherSession, id, ticket.code()));

                List<String> answers = new ArrayList<>();
                for (Future<HttpResponse<String>> attempt : doors.invokeAll(attempts)) {
                    answers.add(attempt.get().body());
                }

                assertThat(answers).containsExactlyInAnyOrder("{\"result\":\"ADMITTED\"}",
                        "{\"result\":\"ALREADY_USED\"}");
                assertThat(ticket.checkedIn()).isTrue();
            }
        }
    }

    @Test
    void codeStaysOutOfTheLog(CapturedOutput output) {
        StoredTicket ticket = confirmedIn(id);

        assertResult(checkIn(owner, id, ticket.code()), "ADMITTED");

        assertThat(output).contains("Check-in ADMITTED: " + ticket.id()).doesNotContain(ticket.code());
    }

    private StoredTicket confirmedIn(String eventId) {
        return in(eventId, "CONFIRMED", false);
    }

    private StoredTicket in(String eventId, String status, boolean checkedIn) {
        return StoredTicket.add(db, UUID.fromString(eventId), TicketCode.draw().value(), status, checkedIn);
    }

    private static HttpResponse<String> checkIn(ApiClient client, String eventId, String code) {
        return client.postJson(checkInsOf(eventId), json(code));
    }

    private static String checkInsOf(String eventId) {
        return pathOf(eventId) + "/check-ins";
    }

    private static String json(String code) {
        return MAPPER.writeValueAsString(Map.of("code", code));
    }

    private static void assertResult(HttpResponse<String> response, String result) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"result\":\"" + result + "\"}");
    }

    private static void assertInvalidCode(HttpResponse<String> response, String code) {
        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(response.body()).isEqualTo(
                "{\"error\":\"invalid_request\",\"fields\":[{\"field\":\"code\",\"code\":\"" + code + "\"}]}");
    }

    private static void assertRefused(HttpResponse<String> response, int status, String error) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).isEqualTo("{\"error\":\"" + error + "\"}");
    }
}
