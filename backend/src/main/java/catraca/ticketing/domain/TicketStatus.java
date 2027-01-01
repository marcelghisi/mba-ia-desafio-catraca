package catraca.ticketing.domain;

public enum TicketStatus {

    PENDING(true), CONFIRMED(true), DECLINED(false), CANCELLED(false), REFUNDED(false);

    private final boolean occupiesSeat;

    TicketStatus(boolean occupiesSeat) {
        this.occupiesSeat = occupiesSeat;
    }

    public boolean occupiesSeat() {
        return occupiesSeat;
    }

    /** What a ticket in this status becomes when its event is cancelled. */
    public TicketStatus afterEventCancellation() {
        return switch (this) {
            case PENDING -> CANCELLED;
            case CONFIRMED -> REFUNDED;
            case DECLINED, CANCELLED, REFUNDED -> this;
        };
    }
}
