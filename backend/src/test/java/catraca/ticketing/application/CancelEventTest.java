package catraca.ticketing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.doAnswer;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventDetails.Input;
import catraca.ticketing.domain.EventStatus;
import catraca.ticketing.domain.TicketCode;
import catraca.ticketing.domain.TicketStatus;
import catraca.ticketing.domain.Tickets;
import catraca.ticketing.infrastructure.GatewayAnswerLoop;

/** Without a web server the gateway loop does not run by itself, so each test decides when an answer is applied. */
@SpringBootTest(webEnvironment = WebEnvironment.NONE)
class CancelEventTest {

    private static final Instant OVERDUE = Instant.now().minus(Duration.ofMinutes(1));
    private static final Instant FAR = Instant.now().plus(Duration.ofHours(1));

    @Autowired
    CreateEvent createEvent;

    @Autowired
    PublishEvent publishEvent;

    @Autowired
    CancelEvent cancelEvent;

    @Autowired
    OrganizerEvents organizerEvents;

    @Autowired
    ApplyGatewayAnswers applyGatewayAnswers;

    @Autowired
    JdbcClient db;

    @Autowired
    PlatformTransactionManager transactions;

    @MockitoSpyBean
    Tickets tickets;

    UUID organizer;
    UUID participant;
    UUID event;

    @BeforeEach
    void emptyTheQueueAndPublishEvent() {
        db.sql("UPDATE tickets SET status = gateway_answer WHERE status = 'PENDING'").update();
        organizer = accountOf("organizador1");
        participant = accountOf("participante1");
        event = published();
    }

    @Test
    void cancelsEventAndItsTicketsTogether() {
        UUID confirmed = ticket(event, TicketStatus.CONFIRMED, "CONFIRMED", OVERDUE);
        UUID checkedIn = ticket(event, TicketStatus.CONFIRMED, "CONFIRMED", OVERDUE);
        db.sql("UPDATE tickets SET checked_in = true WHERE id = ?").param(checkedIn).update();
        UUID pending = ticket(event, TicketStatus.PENDING, "CONFIRMED", FAR);
        UUID declined = ticket(event, TicketStatus.DECLINED, "DECLINED", OVERDUE);
        Event before = organizerEvents.get(organizer, event);

        Event cancelled = cancelEvent.execute(organizer, event);

        assertThat(cancelled).isEqualTo(new Event(event, organizer, before.details(), EventStatus.CANCELLED));
        assertThat(organizerEvents.get(organizer, event)).isEqualTo(cancelled);
        Map.of(confirmed, "REFUNDED", checkedIn, "REFUNDED", pending, "CANCELLED", declined, "DECLINED")
                .forEach((id, status) -> {
                    Map<String, Object> row = row(id);
                    assertThat(row.get("status")).isEqualTo(status);
                    assertThat(row.get("price_paid_cents")).isEqualTo(15000L);
                    assertThat(row.get("checked_in")).isEqualTo(id.equals(checkedIn));
                });
    }

    @Test
    void leavesTicketsOfOtherEventsAlone() {
        UUID other = published();
        UUID confirmed = ticket(other, TicketStatus.CONFIRMED, "CONFIRMED", OVERDUE);
        UUID pending = ticket(other, TicketStatus.PENDING, "CONFIRMED", FAR);
        UUID own = ticket(event, TicketStatus.CONFIRMED, "CONFIRMED", OVERDUE);

        cancelEvent.execute(organizer, event);

        assertThat(statusOf(own)).isEqualTo("REFUNDED");
        assertThat(statusOf(confirmed)).isEqualTo("CONFIRMED");
        assertThat(statusOf(pending)).isEqualTo("PENDING");
        assertThat(organizerEvents.get(organizer, other).status()).isEqualTo(EventStatus.PUBLISHED);
    }

    @Test
    void failureLeavesEverythingAsItWas() {
        UUID confirmed = ticket(event, TicketStatus.CONFIRMED, "CONFIRMED", OVERDUE);
        UUID pending = ticket(event, TicketStatus.PENDING, "CONFIRMED", FAR);
        doAnswer(call -> {
            call.callRealMethod();
            throw new IllegalStateException("fails after changing the tickets");
        }).doCallRealMethod().when(tickets).followCancellationOf(event);

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> cancelEvent.execute(organizer, event));

        assertThat(organizerEvents.get(organizer, event).status()).isEqualTo(EventStatus.PUBLISHED);
        assertThat(statusOf(confirmed)).isEqualTo("CONFIRMED");
        assertThat(statusOf(pending)).isEqualTo("PENDING");

        cancelEvent.execute(organizer, event);

        assertThat(organizerEvents.get(organizer, event).status()).isEqualTo(EventStatus.CANCELLED);
        assertThat(statusOf(confirmed)).isEqualTo("REFUNDED");
        assertThat(statusOf(pending)).isEqualTo("CANCELLED");
    }

    @Test
    void lateGatewayAnswerChangesNothing() {
        List<UUID> overdue = List.of(ticket(event, TicketStatus.PENDING, "CONFIRMED", OVERDUE),
                ticket(event, TicketStatus.PENDING, "DECLINED", OVERDUE));

        cancelEvent.execute(organizer, event);
        applyGatewayAnswers.execute();

        assertThat(overdue).allSatisfy(id -> assertThat(statusOf(id)).isEqualTo("CANCELLED"));
    }

    @Test
    void gatewayAnswerBeingAppliedIsNotLost() {
        UUID approved = ticket(event, TicketStatus.PENDING, "CONFIRMED", OVERDUE);
        UUID declined = ticket(event, TicketStatus.PENDING, "DECLINED", OVERDUE);

        CompletableFuture<Event> cancellation = new TransactionTemplate(transactions).execute(open -> {
            applyGatewayAnswers.execute();
            CompletableFuture<Event> started = CompletableFuture.supplyAsync(
                    () -> cancelEvent.execute(organizer, event));
            Awaitility.await("cancellation waiting for the tickets").until(this::someoneWaitsForALock);
            return started;
        });
        cancellation.join();

        assertThat(statusOf(approved)).isEqualTo("REFUNDED");
        assertThat(statusOf(declined)).isEqualTo("DECLINED");
    }

    @Test
    void concurrentAnswersAndCancellationLeaveNothingAlive() {
        GatewayAnswerLoop loop = new GatewayAnswerLoop(applyGatewayAnswers);

        for (int round = 0; round < 10; round++) {
            UUID disputed = published();
            for (int i = 0; i < 50; i++) {
                ticket(disputed, TicketStatus.PENDING, i % 2 == 0 ? "CONFIRMED" : "DECLINED", OVERDUE);
            }

            // A deadlock would fail one of the two, and join would throw it.
            CompletableFuture.allOf(CompletableFuture.runAsync(loop::applyAllDue),
                    CompletableFuture.runAsync(() -> cancelEvent.execute(organizer, disputed))).join();
            applyGatewayAnswers.execute();

            assertThat(db.sql("SELECT DISTINCT status FROM tickets WHERE event_id = ?").param(disputed)
                    .query(String.class).list())
                    .isNotEmpty().isSubsetOf("CANCELLED", "REFUNDED", "DECLINED");
        }
    }

    private boolean someoneWaitsForALock() {
        return db.sql("SELECT EXISTS (SELECT 1 FROM pg_locks WHERE NOT granted)").query(Boolean.class).single();
    }

    private UUID published() {
        UUID id = createEvent.execute(organizer,
                new Input("Show no bar", "2099-02-12T20:00", "Bar da Esquina", 1000, 15000)).id();
        publishEvent.execute(organizer, id);
        return id;
    }

    private UUID ticket(UUID eventId, TicketStatus status, String answer, Instant answerAt) {
        UUID id = UUID.randomUUID();
        db.sql("""
                INSERT INTO tickets (id, event_id, buyer_account_id, code, status, price_paid_cents, gateway_answer,
                                     gateway_answer_at)
                VALUES (?, ?, ?, ?, ?, 15000, ?, ?)
                """)
                .params(id, eventId, participant, TicketCode.draw().value(), status.name(), answer,
                        answerAt.atOffset(ZoneOffset.UTC))
                .update();
        return id;
    }

    private UUID accountOf(String seeded) {
        return db.sql("SELECT id FROM accounts WHERE email = ?").param(seeded + "@example.com")
                .query(UUID.class).single();
    }

    private Map<String, Object> row(UUID ticketId) {
        return db.sql("SELECT * FROM tickets WHERE id = ?").param(ticketId).query().singleRow();
    }

    private String statusOf(UUID ticketId) {
        return (String) row(ticketId).get("status");
    }
}
