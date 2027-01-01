package catraca.ticketing.application;

import static catraca.shared.FieldError.Code.BELOW_OCCUPIED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import catraca.shared.FieldError;
import catraca.shared.InvalidFields;
import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventDetails.Input;
import catraca.ticketing.domain.OccupiedSeats;

@SpringBootTest
class EditEventTest {

    @Autowired
    CreateEvent createEvent;

    @Autowired
    EditEvent editEvent;

    @Autowired
    OrganizerEvents organizerEvents;

    @Autowired
    JdbcClient db;

    @Autowired
    PlatformTransactionManager transactions;

    /** There is no way to buy a ticket yet, so the seats taken are given here. */
    @MockitoBean
    OccupiedSeats occupiedSeats;

    UUID organizer;
    Event event;

    @BeforeEach
    void createEvent() {
        organizer = db.sql("SELECT id FROM accounts WHERE email = 'organizador1@example.com'")
                .query(UUID.class).single();
        event = createEvent.execute(organizer, withCapacity(5));
    }

    @Test
    void locksEventBeforeCountingSeats() {
        AtomicBoolean lockedWhenCounting = new AtomicBoolean();
        when(occupiedSeats.countFor(event.id())).thenAnswer(call -> {
            lockedWhenCounting.set(isLockedForOthers());
            return 0;
        });

        editEvent.execute(organizer, event.id(), withCapacity(6));

        assertThat(lockedWhenCounting).isTrue();
        assertThat(isLockedForOthers()).isFalse();
    }

    @Test
    void refusesCapacityBelowSeatsTakenAndStoresNothing() {
        when(occupiedSeats.countFor(any())).thenReturn(2);

        assertThatExceptionOfType(InvalidFields.class)
                .isThrownBy(() -> editEvent.execute(organizer, event.id(), withCapacity(1)))
                .satisfies(e -> assertThat(e.errors()).containsExactly(new FieldError("capacity", BELOW_OCCUPIED)));
        assertThat(organizerEvents.get(organizer, event.id())).isEqualTo(event);

        editEvent.execute(organizer, event.id(), withCapacity(2));
        assertThat(organizerEvents.get(organizer, event.id()).details().capacity()).isEqualTo(2);
    }

    private boolean isLockedForOthers() {
        TransactionTemplate other = new TransactionTemplate(transactions);
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return other.execute(status -> db.sql("SELECT id FROM events WHERE id = ? FOR UPDATE SKIP LOCKED")
                .param(event.id()).query(UUID.class).optional().isEmpty());
    }

    private static Input withCapacity(int capacity) {
        return new Input("Show no bar", "2099-02-12T20:00", "Bar da Esquina", capacity, 15000);
    }
}
