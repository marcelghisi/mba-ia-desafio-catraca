package catraca.accounts.api;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import catraca.platform.AccountPrincipal;

/** The role is required for the whole /api/internal/organizer prefix, in SecurityConfig. */
@RestController
class OrganizerProfileController {

    @GetMapping("/api/internal/organizer/profile")
    OrganizerProfileResponse profile(@AuthenticationPrincipal AccountPrincipal organizer) {
        return new OrganizerProfileResponse(organizer.accountId(), organizer.name(), organizer.email());
    }

    record OrganizerProfileResponse(UUID id, String name, String email) {
    }
}
