package catraca.accounts.domain;

import java.util.Optional;

public interface Accounts {

    Optional<Account> findByEmail(Email email);

    /** @throws EmailAlreadyRegistered if the e-mail is taken, even by a simultaneous registration */
    void add(Account account);
}
