package catraca.accounts.domain;

public class EmailAlreadyRegistered extends RuntimeException {

    public EmailAlreadyRegistered() {
        super("There is already an account with this e-mail");
    }
}
