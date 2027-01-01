package catraca.platform;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Body of the session query and of a successful login. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SessionResponse(boolean authenticated, User user) {

    public record User(UUID id, String name, String email, String role) {
    }

    /** @param principal null for a visitor */
    public static SessionResponse of(AccountPrincipal principal) {
        if (principal == null) {
            return new SessionResponse(false, null);
        }
        return new SessionResponse(true,
                new User(principal.accountId(), principal.name(), principal.email(), principal.role()));
    }
}
