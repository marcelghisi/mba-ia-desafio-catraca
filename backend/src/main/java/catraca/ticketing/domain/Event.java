package catraca.ticketing.domain;

import java.time.Instant;
import java.util.UUID;

/** Immutable: each change gives a new event, which still has to be stored. */
public record Event(UUID id, UUID organizerId, EventDetails details, EventStatus status) {

    public static Event draft(UUID organizerId, EventDetails.Input input, Instant now) {
        return new Event(UUID.randomUUID(), organizerId, EventDetails.of(input, 0, now), EventStatus.DRAFT);
    }

    public Event edit(EventDetails.Input input, int occupiedSeats, Instant now) {
        refuseIfCancelled();
        return new Event(id, organizerId, EventDetails.of(input, occupiedSeats, now), status);
    }

    /** The date is not checked again: only creating and editing require it to be in the future. */
    public Event publish() {
        refuseIfCancelled();
        return new Event(id, organizerId, details, EventStatus.PUBLISHED);
    }

    /** There is no way back. The date does not matter: an event that has already started can be cancelled. */
    public Event cancel() {
        refuseIfCancelled();
        if (status != EventStatus.PUBLISHED) {
            throw new EventNotPublished();
        }
        return new Event(id, organizerId, details, EventStatus.CANCELLED);
    }

    public int availableSeats(int occupiedSeats) {
        return status == EventStatus.CANCELLED ? 0 : details.capacity() - occupiedSeats;
    }

    /** The date does not matter: an event that has already started is still on sale. */
    public void refuseIfNotOnSale(int occupiedSeats) {
        if (status != EventStatus.PUBLISHED) {
            throw new EventNotAvailable();
        }
        if (availableSeats(occupiedSeats) <= 0) {
            throw new SoldOut();
        }
    }

    public boolean isOwnedBy(UUID accountId) {
        return organizerId.equals(accountId);
    }

    private void refuseIfCancelled() {
        if (status == EventStatus.CANCELLED) {
            throw new EventCancelled();
        }
    }
}
