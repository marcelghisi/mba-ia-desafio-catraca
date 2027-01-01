package catraca.accounts.domain;

import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.REQUIRED;
import static catraca.shared.FieldError.Code.TOO_LONG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import catraca.shared.FieldError;
import catraca.shared.InvalidFields;

class EmailTest {

    @Test
    void normalizesCaseAndSpaces() {
        assertThat(Email.of("  Novo.Cadastro@Example.COM ").value()).isEqualTo("novo.cadastro@example.com");
    }

    @ParameterizedTest
    @ValueSource(strings = {"sem-arroba.example.com", "a@b", "a b@example.com", "a@exa mple.com", "@example.com",
            "a@", "a@@example.com", "a@b@example.com", "a@.com", "a@example.", "a@example..com", "a\0@example.com"})
    void rejectsMalformed(String raw) {
        assertThat(errorOf(raw)).isEqualTo(new FieldError("email", MALFORMED));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void rejectsMissing(String raw) {
        assertThat(errorOf(raw)).isEqualTo(new FieldError("email", REQUIRED));
    }

    @Test
    void acceptsUpTo254Characters() {
        String domain = "@example.com";
        String longest = "a".repeat(254 - domain.length()) + domain;
        assertThat(Email.of(longest).value()).hasSize(254);
        assertThat(errorOf("a" + longest)).isEqualTo(new FieldError("email", TOO_LONG));
    }

    private static FieldError errorOf(String raw) {
        InvalidFields invalid = catchThrowableOfType(InvalidFields.class, () -> Email.of(raw));
        assertThat(invalid).as("'%s' should be rejected", raw).isNotNull();
        return invalid.errors().getFirst();
    }
}
