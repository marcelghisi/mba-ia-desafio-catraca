package catraca.accounts.api;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import catraca.accounts.application.RegisterParticipant;
import catraca.accounts.domain.Account;
import catraca.accounts.domain.EmailAlreadyRegistered;
import catraca.platform.ErrorBody;

@RestController
@RequestMapping("/api/internal/accounts")
class AccountController {

    private final RegisterParticipant registerParticipant;

    AccountController(RegisterParticipant registerParticipant) {
        this.registerParticipant = registerParticipant;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AccountResponse register(@RequestBody RegistrationRequest request) {
        return AccountResponse.of(registerParticipant.execute(request.name(), request.email(), request.password()));
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> emailTaken(EmailAlreadyRegistered taken) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorBody.of("email_already_registered"));
    }

    record RegistrationRequest(String name, String email, String password) {

        @Override
        public String toString() {
            return "RegistrationRequest[hidden]";
        }
    }

    record AccountResponse(UUID id, String name, String email, String role) {

        static AccountResponse of(Account account) {
            return new AccountResponse(account.id(), account.name().value(), account.email().value(),
                    account.role().name());
        }
    }
}
