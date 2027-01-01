package catraca.accounts.domain;

import java.util.UUID;

public record Account(UUID id, PersonName name, Email email, String passwordHash, Role role) {

    /** Sign-up through the product: the role is not a choice of whoever is registering. */
    public static Account registerParticipant(PersonName name, Email email, String passwordHash) {
        return new Account(UUID.randomUUID(), name, email, passwordHash, Role.PARTICIPANT);
    }

    /** Accounts that come from the seed, the only way to have an organizer. */
    public static Account provision(PersonName name, Email email, String passwordHash, Role role) {
        return new Account(UUID.randomUUID(), name, email, passwordHash, role);
    }

    @Override
    public String toString() {
        return "Account[id=" + id + ", role=" + role + "]";
    }
}
