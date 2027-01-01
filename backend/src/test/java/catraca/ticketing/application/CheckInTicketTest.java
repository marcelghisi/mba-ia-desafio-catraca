package catraca.ticketing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import catraca.support.StoredTicket;
import catraca.ticketing.domain.CheckInResult;
import catraca.ticketing.domain.CheckIns;
import catraca.ticketing.domain.EventDetails.Input;
import catraca.ticketing.domain.TicketCode;

@SpringBootTest
class CheckInTicketTest {

    @Autowired
    CreateEvent createEvent;

    @Autowired
    PublishEvent publishEvent;

    @Autowired
    CheckInTicket checkInTicket;

    @Autowired
    JdbcClient db;

    @Autowired
    PlatformTransactionManager transactions;

    @MockitoSpyBean
    CheckIns checkIns;

    UUID organizer;
    UUID event;
    StoredTicket ticket;

    @BeforeEach
    void publishEventWithConfirmedTicket() {
        organizer = db.sql("SELECT id FROM accounts WHERE email = 'organizador1@example.com'")
                .query(UUID.class).single();
        event = createEvent.execute(organizer,
                new Input("Show no bar", "2099-02-12T20:00", "Bar da Esquina", 5, 10000)).id();
        publishEvent.execute(organizer, event);
        ticket = StoredTicket.add(db, event, TicketCode.draw().value(), "CONFIRMED", false);
    }

    @Test
    void locksEventBeforeReadingTicket() {
        AtomicBoolean lockedWhenReading = new AtomicBoolean();
        doAnswer(call -> {
            lockedWhenReading.set(isLockedForOthers());
            return call.callRealMethod();
        }).when(checkIns).find(any(), any());

        assertThat(checkIn()).isEqualTo(CheckInResult.ADMITTED);

        assertThat(lockedWhenReading).isTrue();
        assertThat(isLockedForOthers()).isFalse();
    }

    @Test
    void waitsForWhoCancelsTheEvent() throws Exception {
        CompletableFuture<CheckInResult> waiting = new TransactionTemplate(transactions).execute(status -> {
            db.sql("SELECT id FROM events WHERE id = ? FOR UPDATE").param(event).query(UUID.class).single();
            int holder = db.sql("SELECT pg_backend_pid()").query(Integer.class).single();
            CompletableFuture<CheckInResult> started = CompletableFuture.supplyAsync(this::checkIn);
            Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> someoneWaitsFor(holder));
            db.sql("UPDATE events SET status = 'CANCELLED' WHERE id = ?").param(event).update();
            db.sql("UPDATE tickets SET status = 'REFUNDED' WHERE event_id = ?").param(event).update();
            assertThat(started).isNotDone();
            return started;
        });

        assertThat(waiting.get(10, TimeUnit.SECONDS)).isEqualTo(CheckInResult.EVENT_CANCELLED);
        assertThat(ticket.checkedIn()).isFalse();
    }

    @Test
    void failureToStoreAdmitsNobody() {
        doAnswer(call -> {
            call.callRealMethod();
            throw new IllegalStateException("database gone");
        }).doCallRealMethod().when(checkIns).markUsed(ticket.id());

        assertThatIllegalStateException().isThrownBy(this::checkIn).withMessage("database gone");
        assertThat(ticket.checkedIn()).isFalse();

        assertThat(checkIn()).isEqualTo(CheckInResult.ADMITTED);
        assertThat(ticket.checkedIn()).isTrue();
    }

    @Test
    void ticketThatCouldNotBeMarkedIsNotAdmitted() {
        doReturn(false).when(checkIns).markUsed(ticket.id());

        assertThatIllegalStateException().isThrownBy(this::checkIn);

        assertThat(ticket.checkedIn()).isFalse();
    }

    @Test
    void databaseMarksOnlyConfirmedTicketsAndOnlyOnce() {
        StoredTicket refunded = StoredTicket.add(db, event, TicketCode.draw().value(), "REFUNDED", false);

        assertThat(checkIns.markUsed(ticket.id())).isTrue();
        assertThat(checkIns.markUsed(ticket.id())).isFalse();
        assertThat(checkIns.markUsed(refunded.id())).isFalse();
        assertThat(refunded.checkedIn()).isFalse();
    }

    private CheckInResult checkIn() {
        return checkInTicket.execute(organizer, event, ticket.code());
    }

    private boolean someoneWaitsFor(int holder) {
        return db.sql("SELECT count(*) FROM pg_stat_activity WHERE ? = ANY (pg_blocking_pids(pid))").param(holder)
                .query(Integer.class).single() > 0;
    }

    private boolean isLockedForOthers() {
        TransactionTemplate other = new TransactionTemplate(transactions);
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return other.execute(status -> db.sql("SELECT id FROM events WHERE id = ? FOR UPDATE SKIP LOCKED")
                .param(event).query(UUID.class).optional().isEmpty());
    }
}
