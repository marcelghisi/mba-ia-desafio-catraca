package catraca.ticketing.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventDetails.Input;
import catraca.ticketing.domain.TicketCode;
import catraca.ticketing.domain.TicketStatus;
import catraca.ticketing.infrastructure.GatewayAnswerLoop;

/** Without a web server the loop does not run by itself, so each test decides when it does. */
@SpringBootTest(webEnvironment = WebEnvironment.NONE)
class ApplyGatewayAnswersTest {

    private static final Instant OVERDUE = Instant.now().minus(Duration.ofMinutes(1));

    @Autowired
    ApplicationContext context;

    @Autowired
    CreateEvent createEvent;

    @Autowired
    ApplyGatewayAnswers applyGatewayAnswers;

    @Autowired
    JdbcClient db;

    UUID buyer;
    Event event;

    @BeforeEach
    void emptyTheQueueAndCreateEvent() {
        db.sql("UPDATE tickets SET status = gateway_answer WHERE status = 'PENDING'").update();
        UUID organizer = db.sql("SELECT id FROM accounts WHERE email = 'organizador1@example.com'")
                .query(UUID.class).single();
        buyer = db.sql("SELECT id FROM accounts WHERE email = 'participante1@example.com'")
                .query(UUID.class).single();
        event = createEvent.execute(organizer,
                new Input("Show no bar", "2099-02-12T20:00", "Bar da Esquina", 1000, 15000));
    }

    @Test
    void loopDoesNotRunOutsideTheWebServer() {
        assertThat(context.getBeansOfType(GatewayAnswerLoop.class)).isEmpty();
    }

    @Test
    void answerChangesOnlyPendingTickets() {
        Map<TicketStatus, UUID> overdue = Stream.of(TicketStatus.values())
                .collect(Collectors.toMap(status -> status, status -> ticket(status, "CONFIRMED", OVERDUE)));
        UUID refused = ticket(TicketStatus.PENDING, "DECLINED", OVERDUE);
        UUID notDue = ticket(TicketStatus.PENDING, "CONFIRMED", Instant.now().plus(Duration.ofHours(1)));

        applyGatewayAnswers.execute();

        assertThat(statusOf(overdue.remove(TicketStatus.PENDING))).isEqualTo("CONFIRMED");
        overdue.forEach((status, id) -> assertThat(statusOf(id)).isEqualTo(status.name()));
        assertThat(statusOf(refused)).isEqualTo("DECLINED");
        assertThat(statusOf(notDue)).isEqualTo("PENDING");
    }

    @Test
    void oneRunAppliesOneBatchStartingWithTheOldest() {
        List<UUID> tickets = Stream.iterate(0, i -> i + 1).limit(101)
                .map(i -> ticket(TicketStatus.PENDING, "CONFIRMED", OVERDUE.plusMillis(i))).toList();

        assertThat(applyGatewayAnswers.execute()).as("batch came full").isTrue();
        assertThat(statusOf(tickets.getFirst())).isEqualTo("CONFIRMED");
        assertThat(statusOf(tickets.getLast())).isEqualTo("PENDING");

        assertThat(applyGatewayAnswers.execute()).as("batch came full").isFalse();
        assertThat(statusOf(tickets.getLast())).isEqualTo("CONFIRMED");
    }

    @Test
    void repeatsUntilTheQueueIsEmpty() {
        overdueTickets(250);

        new GatewayAnswerLoop(applyGatewayAnswers).applyAllDue();

        assertThat(countOf("CONFIRMED")).isEqualTo(250);
    }

    @Test
    void concurrentLoopsApplyEachAnswerOnce() {
        overdueTickets(250);
        GatewayAnswerLoop loop = new GatewayAnswerLoop(applyGatewayAnswers);

        CompletableFuture.allOf(CompletableFuture.runAsync(loop::applyAllDue),
                CompletableFuture.runAsync(loop::applyAllDue)).join();

        assertThat(countOf("CONFIRMED")).isEqualTo(250);
    }

    private void overdueTickets(int quantity) {
        for (int i = 0; i < quantity; i++) {
            ticket(TicketStatus.PENDING, "CONFIRMED", OVERDUE);
        }
    }

    private UUID ticket(TicketStatus status, String answer, Instant answerAt) {
        UUID id = UUID.randomUUID();
        db.sql("""
                INSERT INTO tickets (id, event_id, buyer_account_id, code, status, price_paid_cents, gateway_answer,
                                     gateway_answer_at)
                VALUES (?, ?, ?, ?, ?, 15000, ?, ?)
                """)
                .params(id, event.id(), buyer, TicketCode.draw().value(), status.name(), answer,
                        answerAt.atOffset(ZoneOffset.UTC))
                .update();
        return id;
    }

    private String statusOf(UUID id) {
        return db.sql("SELECT status FROM tickets WHERE id = ?").param(id).query(String.class).single();
    }

    private int countOf(String status) {
        return db.sql("SELECT count(*) FROM tickets WHERE event_id = ? AND status = ?").params(event.id(), status)
                .query(Integer.class).single();
    }
}
