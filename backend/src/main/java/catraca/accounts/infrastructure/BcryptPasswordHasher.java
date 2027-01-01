package catraca.accounts.infrastructure;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import catraca.accounts.domain.PasswordHasher;
import catraca.accounts.domain.RawPassword;

@Component
class BcryptPasswordHasher implements PasswordHasher {

    private final PasswordEncoder encoder;

    BcryptPasswordHasher(PasswordEncoder encoder) {
        this.encoder = encoder;
    }

    @Override
    public String hash(RawPassword password) {
        return encoder.encode(password.value());
    }
}
