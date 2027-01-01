package catraca.accounts.domain;

import static catraca.shared.FieldError.Code.REQUIRED;
import static catraca.shared.FieldError.Code.TOO_LONG;

import java.nio.charset.StandardCharsets;

import catraca.shared.InvalidFields;

/** Password as typed. bcrypt ignores everything after 72 bytes, so longer ones are refused. */
public record RawPassword(String value) {

    private static final int MAX_BYTES = 72;

    public RawPassword {
        if (value == null || value.isEmpty()) {
            throw new InvalidFields("password", REQUIRED);
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new InvalidFields("password", TOO_LONG);
        }
    }

    public static RawPassword of(String raw) {
        return new RawPassword(raw);
    }

    @Override
    public String toString() {
        return "RawPassword[hidden]";
    }
}
