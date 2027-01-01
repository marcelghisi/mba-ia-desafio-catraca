package catraca.ticketing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import catraca.ticketing.domain.Buyer;
import catraca.ticketing.domain.CardNumber;
import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventDetails.Input;
import catraca.ticketing.domain.OccupiedSeats;
import catraca.ticketing.domain.PaymentGateway;
import catraca.ticketing.domain.SoldOut;
import catraca.ticketing.domain.Ticket;
import catraca.ticketing.domain.TicketCode;
import catraca.ticketing.domain.TicketStatus;
import catraca.ticketing.domain.Tickets;

@SpringBootTest
class PurchaseTicketTest {

    private static final CardNumber CARD = CardNumber.of("4000000000000003");

    @Autowired
    CreateEvent createEvent;

    @Autowired
    PublishEvent publishEvent;

    @Autowired
    EditEvent editEvent;

    @Autowired
    PurchaseTicket purchaseTicket;

    @Autowired
    JdbcClient db;

    @Autowired
    PlatformTransactionManager transactions;

    @MockitoSpyBean
    OccupiedSeats occupiedSeats;

    @MockitoSpyBean
    PaymentGateway gateway;

    @MockitoSpyBean
    Tickets tickets;

    UUID organizer;
    Buyer buyer;
    Event event;

    @BeforeEach
    void publishEvent() {
        organizer = accountOf("organizador1");
        buyer = new Buyer(accountOf("participante1"));
        event = createEvent.execute(organizer, eventOf(2, 10000));
        publishEvent.execute(organizer, event.id());
    }

    @Test
    void storesPendingTicketWithTheScheduledAnswer() {
        Instant before = Instant.now();

        Tickets.WithEvent bought = purchaseTicket.execute(buyer, event.id(), CARD);

        Ticket ticket = bought.ticket();
        assertThat(bought.eventName()).isEqualTo("Show no bar");
        assertThat(ticket.status()).isEqualTo(TicketStatus.PENDING);
        assertThat(ticket.answer().status()).isEqualTo(TicketStatus.CONFIRMED);
        assertThat(ticket.answer().at()).isAfter(before);
        assertThat(tickets.boughtBy(buyer).getFirst().ticket()).usingRecursiveComparison()
                .withComparatorForType((a, b) -> Math.abs(a.toEpochMilli() - b.toEpochMilli()) <= 1 ? 0 : 1,
                        Instant.class)
                .isEqualTo(ticket);
        assertThat(occupiedSeats.countFor(event.id())).isEqualTo(1);
    }

    @Test
    void locksEventBeforeCountingSeatsAndBeforeCharging() {
        AtomicBoolean lockedWhenCounting = new AtomicBoolean();
        AtomicBoolean lockedWhenCharging = new AtomicBoolean();
        doAnswer(call -> {
            lockedWhenCounting.set(isLockedForOthers());
            return call.callRealMethod();
        }).when(occupiedSeats).countFor(event.id());
        doAnswer(call -> {
            lockedWhenCharging.set(isLockedForOthers());
            return call.callRealMethod();
        }).when(gateway).charge(any());

        purchaseTicket.execute(buyer, event.id(), CARD);

        assertThat(lockedWhenCounting).isTrue();
        assertThat(lockedWhenCharging).isTrue();
        assertThat(isLockedForOthers()).isFalse();
    }

    @Test
    void drawsAnotherCodeWhenTaken() {
        TicketCode taken = purchaseTicket.execute(buyer, event.id(), CARD).ticket().code();
        AtomicReference<TicketCode> drawnNext = new AtomicReference<>();
        doAnswer(firstTry -> {
            Ticket drawn = firstTry.getArgument(0);
            firstTry.getArguments()[0] = withCode(drawn, taken);
            return firstTry.callRealMethod();
        }).doAnswer(secondTry -> {
            drawnNext.set(secondTry.<Ticket>getArgument(0).code());
            return secondTry.callRealMethod();
        }).when(tickets).add(any());

        Ticket second = purchaseTicket.execute(buyer, event.id(), CARD).ticket();

        verify(tickets, times(3)).add(any());
        assertThat(second.code()).isEqualTo(drawnNext.get()).isNotEqualTo(taken);
        assertThat(codesOfEvent()).containsExactlyInAnyOrder(taken.value(), second.code().value());
    }

    @Test
    void priceChangeKeepsPricePaidBefore() {
        Ticket before = purchaseTicket.execute(buyer, event.id(), CARD).ticket();
        editEvent.execute(organizer, event.id(), eventOf(2, 15000));
        Ticket after = purchaseTicket.execute(buyer, event.id(), CARD).ticket();

        assertThat(pricePaid(before)).isEqualTo(10000);
        assertThat(pricePaid(after)).isEqualTo(15000);
    }

    @Test
    void soldOutIsRefusedWithoutCharging() {
        purchaseTicket.execute(buyer, event.id(), CARD);
        purchaseTicket.execute(buyer, event.id(), CARD);

        assertThatExceptionOfType(SoldOut.class).isThrownBy(() -> purchaseTicket.execute(buyer, event.id(), CARD));

        verify(gateway, times(2)).charge(any());
        assertThat(codesOfEvent()).hasSize(2);
    }

    private UUID accountOf(String seeded) {
        return db.sql("SELECT id FROM accounts WHERE email = ?").param(seeded + "@example.com")
                .query(UUID.class).single();
    }

    private long pricePaid(Ticket ticket) {
        return db.sql("SELECT price_paid_cents FROM tickets WHERE id = ?").param(ticket.id())
                .query(Long.class).single();
    }

    private List<String> codesOfEvent() {
        return db.sql("SELECT code FROM tickets WHERE event_id = ?").param(event.id()).query(String.class).list();
    }

    private boolean isLockedForOthers() {
        TransactionTemplate other = new TransactionTemplate(transactions);
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return other.execute(status -> db.sql("SELECT id FROM events WHERE id = ? FOR UPDATE SKIP LOCKED")
                .param(event.id()).query(UUID.class).optional().isEmpty());
    }

    private static Ticket withCode(Ticket ticket, TicketCode code) {
        return new Ticket(ticket.id(), ticket.eventId(), ticket.buyer(), code, ticket.status(),
                ticket.pricePaidCents(), ticket.checkedIn(), ticket.answer());
    }

    private static Input eventOf(int capacity, int priceCents) {
        return new Input("Show no bar", "2099-02-12T20:00", "Bar da Esquina", capacity, priceCents);
    }
}
