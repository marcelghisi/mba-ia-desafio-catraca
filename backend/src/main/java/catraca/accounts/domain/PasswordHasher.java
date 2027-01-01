package catraca.accounts.domain;

public interface PasswordHasher {

    String hash(RawPassword password);
}
