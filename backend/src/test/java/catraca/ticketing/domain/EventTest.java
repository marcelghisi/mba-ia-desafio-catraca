package catraca.ticketing.domain;

import static catraca.shared.FieldError.Code.BELOW_OCCUPIED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import catraca.shared.FieldError;
import catraca.shared.InvalidFields;
import catraca.ticketing.domain.EventDetails.Input;

class EventTest {

    private static final Instant NOW = Instant.parse("2027-01-01T14:00:00Z");
    private static final UUID ORGANIZER = UUID.randomUUID();

    @Test
    void newEventIsDraft() {
        Event event = Event.draft(ORGANIZER, withCapacity(5), NOW);

        assertThat(event.status()).isEqualTo(EventStatus.DRAFT);
        assertThat(event.id()).isNotNull();
        assertThat(event.isOwnedBy(ORGANIZER)).isTrue();
        assertThat(event.isOwnedBy(UUID.randomUUID())).isFalse();
        assertThat(event.details().name()).isEqualTo("Show no bar");
    }

    @Test
    void editChangesOnlyTheDetails() {
        Event published = event(EventStatus.PUBLISHED);

        Event edited = published.edit(withCapacity(12), 0, NOW);

        assertThat(edited).isEqualTo(new Event(published.id(), ORGANIZER,
                EventDetails.of(withCapacity(12), 0, NOW), EventStatus.PUBLISHED));
    }

    @Test
    void rejectsCapacityBelowOccupiedSeats() {
        Event event = event(EventStatus.PUBLISHED);

        assertThatExceptionOfType(InvalidFields.class)
                .isThrownBy(() -> event.edit(withCapacity(1), 2, NOW))
                .satisfies(e -> assertThat(e.errors()).containsExactly(new FieldError("capacity", BELOW_OCCUPIED)));
        assertThat(event.details().capacity()).isEqualTo(5);
    }

    @Test
    void acceptsCapacityEqualToOccupiedSeats() {
        assertThat(event(EventStatus.PUBLISHED).edit(withCapacity(2), 2, NOW).details().capacity()).isEqualTo(2);
    }

    @Test
    void availableSeatsSubtractOccupied() {
        assertThat(event(EventStatus.PUBLISHED).availableSeats(2)).isEqualTo(3);
    }

    @Test
    void cancelledEventHasNoAvailableSeats() {
        assertThat(event(EventStatus.CANCELLED).availableSeats(2)).isZero();
    }

    @Test
    void cancelledEventRefusesEditAndPublish() {
        Event cancelled = event(EventStatus.CANCELLED);

        assertThatExceptionOfType(EventCancelled.class).isThrownBy(() -> cancelled.edit(withCapacity(0), 0, NOW));
        assertThatExceptionOfType(EventCancelled.class).isThrownBy(cancelled::publish);
    }

    @Test
    void publishesDraftWhoseDateHasPassed() {
        Event draft = event(EventStatus.DRAFT);
        Event overdue = new Event(draft.id(), ORGANIZER,
                new EventDetails("Show no bar", NOW.minusSeconds(86_400), "Bar da Esquina", 5, 15000),
                EventStatus.DRAFT);

        Event published = overdue.publish();

        assertThat(published.status()).isEqualTo(EventStatus.PUBLISHED);
        assertThat(published.details()).isEqualTo(overdue.details());
    }

    @Test
    void publishingTwiceKeepsPublished() {
        Event published = event(EventStatus.DRAFT).publish();

        assertThat(published.publish()).isEqualTo(published);
    }

    @Test
    void cancelsOnlyPublishedEvent() {
        Event published = event(EventStatus.PUBLISHED);

        assertThat(published.cancel())
                .isEqualTo(new Event(published.id(), ORGANIZER, published.details(), EventStatus.CANCELLED));
        assertThatExceptionOfType(EventNotPublished.class).isThrownBy(() -> event(EventStatus.DRAFT).cancel());
        assertThatExceptionOfType(EventCancelled.class).isThrownBy(() -> event(EventStatus.CANCELLED).cancel());
    }

    @Test
    void cancelsPublishedEventAfterItsStart() {
        Event started = new Event(UUID.randomUUID(), ORGANIZER,
                new EventDetails("Show no bar", NOW.minusSeconds(3_600), "Bar da Esquina", 5, 15000),
                EventStatus.PUBLISHED);

        assertThat(started.cancel().status()).isEqualTo(EventStatus.CANCELLED);
    }

    @Test
    void sellsOnlyPublishedEventWithFreeSeat() {
        for (EventStatus status : List.of(EventStatus.DRAFT, EventStatus.CANCELLED)) {
            assertThatExceptionOfType(EventNotAvailable.class).isThrownBy(() -> event(status).refuseIfNotOnSale(0));
            assertThatExceptionOfType(EventNotAvailable.class).isThrownBy(() -> event(status).refuseIfNotOnSale(5));
        }
        assertThatExceptionOfType(SoldOut.class).isThrownBy(() -> event(EventStatus.PUBLISHED).refuseIfNotOnSale(5));
        assertThatNoException().isThrownBy(() -> event(EventStatus.PUBLISHED).refuseIfNotOnSale(4));
    }

    @Test
    void sellsPublishedEventAfterItsStart() {
        Event started = new Event(UUID.randomUUID(), ORGANIZER,
                new EventDetails("Show no bar", NOW.minusSeconds(3_600), "Bar da Esquina", 5, 15000),
                EventStatus.PUBLISHED);

        assertThatNoException().isThrownBy(() -> started.refuseIfNotOnSale(0));
    }

    private static Event event(EventStatus status) {
        return new Event(UUID.randomUUID(), ORGANIZER,
                new EventDetails("Show no bar", Instant.parse("2027-02-12T23:00:00Z"), "Bar da Esquina", 5, 15000),
                status);
    }

    private static Input withCapacity(int capacity) {
        return new Input("Show no bar", "2027-02-12T20:00", "Bar da Esquina", capacity, 15000);
    }
}
