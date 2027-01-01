package catraca.accounts.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import catraca.accounts.domain.Account;
import catraca.accounts.domain.Accounts;
import catraca.accounts.domain.Email;
import catraca.accounts.domain.EmailAlreadyRegistered;
import catraca.accounts.domain.PasswordHasher;
import catraca.accounts.domain.PersonName;
import catraca.accounts.domain.RawPassword;
import catraca.shared.Validation;

@Service
public class RegisterParticipant {

    private static final Logger log = LoggerFactory.getLogger(RegisterParticipant.class);

    private final Accounts accounts;
    private final PasswordHasher hasher;

    public RegisterParticipant(Accounts accounts, PasswordHasher hasher) {
        this.accounts = accounts;
        this.hasher = hasher;
    }

    public Account execute(String name, String email, String password) {
        Validation validation = new Validation();
        PersonName validName = validation.collect(() -> PersonName.of(name));
        Email validEmail = validation.collect(() -> Email.of(email));
        RawPassword validPassword = validation.collect(() -> RawPassword.of(password));
        validation.throwIfInvalid();

        if (accounts.findByEmail(validEmail).isPresent()) {
            throw new EmailAlreadyRegistered();
        }
        Account account = Account.registerParticipant(validName, validEmail, hasher.hash(validPassword));
        accounts.add(account);
        log.info("Participant registered: {}", account.id());
        return account;
    }
}
