package catraca.ticketing.domain;

import java.util.UUID;

/**
 * Who bought a ticket: the account of a participant or, in a partner's sale, just an e-mail. Never both, because an
 * e-mail that matches an account does not make the ticket theirs.
 */
public record Buyer(UUID accountId, BuyerEmail email) {

    public Buyer {
        if ((accountId == null) == (email == null)) {
            throw new IllegalArgumentException("A buyer is either an account or an e-mail");
        }
    }

    public Buyer(UUID accountId) {
        this(accountId, null);
    }

    public Buyer(BuyerEmail email) {
        this(null, email);
    }
}
