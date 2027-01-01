package catraca.ticketing.domain;

import java.util.Objects;
import java.util.UUID;

/** Who bought a ticket: for now, always the account of a participant. */
public record Buyer(UUID accountId) {

    public Buyer {
        Objects.requireNonNull(accountId);
    }
}
