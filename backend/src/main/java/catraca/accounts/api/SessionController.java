package catraca.accounts.api;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import catraca.platform.AccountPrincipal;
import catraca.platform.SessionResponse;

/** Only the query. Login and logout on this same path are answered by Spring Security. */
@RestController
class SessionController {

    @GetMapping("/api/internal/session")
    SessionResponse current(@AuthenticationPrincipal AccountPrincipal principal) {
        return SessionResponse.of(principal);
    }
}
