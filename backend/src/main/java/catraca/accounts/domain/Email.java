package catraca.accounts.domain;

import catraca.shared.EmailFormat;

/** Login e-mail, always trimmed and in lower case, so that two spellings are the same account. */
public record Email(String value) {

    public Email {
        value = EmailFormat.normalize("email", value);
    }

    public static Email of(String raw) {
        return new Email(raw);
    }
}
