package catraca.accounts.domain;

import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.REQUIRED;
import static catraca.shared.FieldError.Code.TOO_LONG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.Test;

import catraca.shared.FieldError;
import catraca.shared.InvalidFields;

class AccountTest {

    @Test
    void registrationAlwaysCreatesParticipant() {
        Account account = Account.registerParticipant(PersonName.of("Ana"), Email.of("ana@example.com"), "hash");

        assertThat(account.role()).isEqualTo(Role.PARTICIPANT);
        assertThat(account.id()).isNotNull();
    }

    @Test
    void hashIsNeverPrinted() {
        Account account = Account.registerParticipant(PersonName.of("Ana"), Email.of("ana@example.com"), "o-hash");

        assertThat(account.toString()).doesNotContain("o-hash");
    }

    @Test
    void nameIsTrimmedAndHasUpTo200Characters() {
        assertThat(PersonName.of("  Ana Lima ").value()).isEqualTo("Ana Lima");
        assertThat(PersonName.of("😀".repeat(200)).value()).isEqualTo("😀".repeat(200));
        assertNameRejected(null, REQUIRED);
        assertNameRejected("  ", REQUIRED);
        assertNameRejected("a".repeat(201), TOO_LONG);
        assertNameRejected("a\0b", MALFORMED);
        assertNameRejected("a\uD800", MALFORMED);
    }

    private static void assertNameRejected(String raw, FieldError.Code code) {
        assertThatExceptionOfType(InvalidFields.class)
                .isThrownBy(() -> PersonName.of(raw))
                .satisfies(e -> assertThat(e.errors()).containsExactly(new FieldError("name", code)));
    }
}
