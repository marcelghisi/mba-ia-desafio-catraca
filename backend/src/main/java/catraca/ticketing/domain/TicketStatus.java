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
}
