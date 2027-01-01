package catraca.accounts.domain;

import static catraca.shared.FieldError.Code.REQUIRED;
import static catraca.shared.FieldError.Code.TOO_LONG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.Test;

import catraca.shared.FieldError;
import catraca.shared.InvalidFields;

class RawPasswordTest {

    @Test
    void rejectsEmptyAndOver72Bytes() {
        assertRejected(null, REQUIRED);
        assertRejected("", REQUIRED);
        assertRejected("a".repeat(73), TOO_LONG);
        assertRejected("ç".repeat(37), TOO_LONG);

        assertThat(RawPassword.of("a".repeat(72)).value()).hasSize(72);
        assertThat(RawPassword.of("ç".repeat(36)).value()).hasSize(36);
        assertThat(RawPassword.of(" ").value()).isEqualTo(" ");
    }

    @Test
    void isNeverPrinted() {
        assertThat(RawPassword.of("segredo-123").toString()).doesNotContain("segredo-123");
    }

    private static void assertRejected(String raw, FieldError.Code code) {
        assertThatExceptionOfType(InvalidFields.class)
                .isThrownBy(() -> RawPassword.of(raw))
                .satisfies(e -> assertThat(e.errors()).containsExactly(new FieldError("password", code)));
    }
}
