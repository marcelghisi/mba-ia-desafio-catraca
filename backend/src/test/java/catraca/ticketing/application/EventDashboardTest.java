package catraca.ticketing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import catraca.support.StoredTicket;
import catraca.ticketing.domain.Dashboard;
import catraca.ticketing.domain.EventDetails.Input;
import catraca.ticketing.domain.EventNotFound;
import catraca.ticketing.domain.TicketCode;
import catraca.ticketing.domain.TicketGroups;

/** Without a web server the gateway loop does not run by itself, so only the cancellation changes a ticket. */
@SpringBootTest(webEnvironment = WebEnvironment.NONE)
class EventDashboardTest {

    private static final Dashboard BEFORE = new Dashboard(2, 1, 1, 7, 23000, 0);
    private static final Dashboard AFTER = new Dashboard(0, 0, 0, 0, 0, 2);

    @Autowired
    CreateEvent createEvent;

    @Autowired
    PublishEvent publishEvent;

    @Autowired
    CancelEvent cancelEvent;

    @Autowired
    EventDashboard eventDashboard;

    @Autowired
    JdbcClient db;

    @MockitoSpyBean
    TicketGroups ticketGroups;

    UUID organizer;

    @BeforeEach
    void findOrganizer() {
        organizer = accountOf("organizador1");
    }

    @Test
    void neverMixesBeforeAndAfterCancellation() {
        for (int round = 0; round < 10; round++) {
            UUID event = eventWithTickets();
            assertThat(eventDashboard.get(organizer, event)).isEqualTo(BEFORE);

            CompletableFuture<Void> cancellation = CompletableFuture.runAsync(
                    () -> cancelEvent.execute(organizer, event));
            while (!cancellation.isDone()) {
                assertThat(eventDashboard.get(organizer, event)).isIn(BEFORE, AFTER);
            }
            cancellation.join();

            assertThat(eventDashboard.get(organizer, event)).isEqualTo(AFTER);
        }
    }

    /** The same dispute without depending on luck: the event is cancelled exactly between the two queries. */
    @Test
    void cancellationBetweenTheTwoQueriesIsNotSeen() {
        UUID event = eventWithTickets();
        doAnswer(call -> {
            CompletableFuture.runAsync(() -> cancelEvent.execute(organizer, event)).join();
            return call.callRealMethod();
        }).doCallRealMethod().when(ticketGroups).of(event);

        assertThat(eventDashboard.get(organizer, event)).isEqualTo(BEFORE);
        assertThat(eventDashboard.get(organizer, event)).isEqualTo(AFTER);
    }

    @Test
    void someoneElsesTicketsAreNotEvenRead() {
        UUID event = eventWithTickets();

        assertThatExceptionOfType(EventNotFound.class)
                .isThrownBy(() -> eventDashboard.get(accountOf("organizador2"), event));

        verify(ticketGroups, never()).of(any());
    }

    private UUID eventWithTickets() {
        UUID id = createEvent.execute(organizer,
                new Input("Show no bar", "2099-02-12T20:00", "Bar da Esquina", 10, 15000)).id();
        publishEvent.execute(organizer, id);
        ticket(id, "CONFIRMED", false, 15000);
        ticket(id, "CONFIRMED", true, 8000);
        ticket(id, "PENDING", false, 7000);
        ticket(id, "DECLINED", false, 6000);
        return id;
    }

    private void ticket(UUID event, String status, boolean checkedIn, long pricePaidCents) {
        StoredTicket.add(db, event, TicketCode.draw().value(), status, checkedIn, pricePaidCents);
    }

    private UUID accountOf(String seeded) {
        return db.sql("SELECT id FROM accounts WHERE email = ?").param(seeded + "@example.com")
                .query(UUID.class).single();
    }
}
