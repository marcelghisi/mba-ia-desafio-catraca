package catraca.accounts.infrastructure;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import catraca.accounts.domain.Accounts;
import catraca.accounts.domain.Email;
import catraca.platform.AccountPrincipal;
import catraca.shared.InvalidFields;

@Component
class AccountUserDetailsService implements UserDetailsService {

    private final Accounts accounts;

    AccountUserDetailsService(Accounts accounts) {
        this.accounts = accounts;
    }

    @Override
    public UserDetails loadUserByUsername(String typedEmail) {
        return accounts.findByEmail(parse(typedEmail))
                .map(account -> new AccountPrincipal(account.id(), account.name().value(), account.email().value(),
                        account.role().name(), account.passwordHash()))
                .orElseThrow(() -> new UsernameNotFoundException("Unknown e-mail"));
    }

    private static Email parse(String typedEmail) {
        try {
            return Email.of(typedEmail);
        } catch (InvalidFields invalid) {
            throw new UsernameNotFoundException("Malformed e-mail", invalid);
        }
    }
}
