package catraca.accounts.application;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import catraca.accounts.domain.Account;
import catraca.accounts.domain.Accounts;
import catraca.accounts.domain.Email;
import catraca.accounts.domain.EmailAlreadyRegistered;
import catraca.accounts.domain.PartnerKey;
import catraca.accounts.domain.PartnerKeys;
import catraca.accounts.domain.PasswordHasher;
import catraca.accounts.domain.PersonName;
import catraca.accounts.domain.RawPassword;
import catraca.accounts.domain.Role;

/**
 * Guarantees the fictional accounts and partner key documented in the README, leaving alone what already exists.
 * The password of each account is its own name.
 */
@Service
public class SeedAccounts {

    private static final Logger log = LoggerFactory.getLogger(SeedAccounts.class);

    private static final List<Seed> ACCOUNTS = List.of(
            new Seed("organizador1", Role.ORGANIZER),
            new Seed("organizador2", Role.ORGANIZER),
            new Seed("participante1", Role.PARTICIPANT));
    /** Stored in plain text, so it must never contain the key. */
    private static final String PARTNER_NAME = "Parceiro de demonstração";
    private static final String PARTNER_KEY = "parceiro1";

    private final Accounts accounts;
    private final PartnerKeys partnerKeys;
    private final PasswordHasher hasher;

    public SeedAccounts(Accounts accounts, PartnerKeys partnerKeys, PasswordHasher hasher) {
        this.accounts = accounts;
        this.partnerKeys = partnerKeys;
        this.hasher = hasher;
    }

    public void execute() {
        long created = ACCOUNTS.stream().filter(this::createIfAbsent).count();
        partnerKeys.addIfAbsent(PartnerKey.of(PARTNER_NAME, PARTNER_KEY));
        log.info("Seed finished: {} of {} accounts created", created, ACCOUNTS.size());
    }

    private boolean createIfAbsent(Seed seed) {
        Email email = Email.of(seed.name() + "@example.com");
        if (accounts.findByEmail(email).isPresent()) {
            return false;
        }
        String hash = hasher.hash(RawPassword.of(seed.name()));
        try {
            accounts.add(Account.provision(PersonName.of(seed.name()), email, hash, seed.role()));
            return true;
        } catch (EmailAlreadyRegistered simultaneousSeed) {
            return false;
        }
    }

    private record Seed(String name, Role role) {
    }
}
