package catraca.platform;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Who is in the session. Any controller of any context gets it with {@code @AuthenticationPrincipal};
 * {@code accountId} is the only link between contexts.
 */
public final class AccountPrincipal implements UserDetails, CredentialsContainer {

    private final UUID accountId;
    private final String name;
    private final String email;
    private final String role;
    private String passwordHash;

    public AccountPrincipal(UUID accountId, String name, String email, String role, String passwordHash) {
        this.accountId = accountId;
        this.name = name;
        this.email = email;
        this.role = role;
        this.passwordHash = passwordHash;
    }

    public UUID accountId() {
        return accountId;
    }

    public String name() {
        return name;
    }

    public String email() {
        return email;
    }

    public String role() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }

    @Override
    public String toString() {
        return "AccountPrincipal[accountId=" + accountId + ", role=" + role + "]";
    }
}
