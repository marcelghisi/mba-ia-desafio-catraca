package catraca.ticketing.domain;

import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;

import org.junit.jupiter.api.Test;

import catraca.shared.FieldError;
import catraca.shared.InvalidFields;

class TypedCodeTest {

    @Test
    void ignoresCaseAndSurroundingSpaces() {
        assertThat(TypedCode.of(" k7m2q9xa ").value()).isEqualTo("K7M2Q9XA");
    }

    @Test
    void refusesEmptyAndNonTextCodes() {
        assertRefused(null, REQUIRED);
        assertRefused("", REQUIRED);
        assertRefused("   ", REQUIRED);
        assertRefused(12345678, MALFORMED);
        assertRefused(List.of("K7M2Q9XA"), MALFORMED);
    }

    @Test
    void neverShowsItself() {
        assertThat(TypedCode.of("K7M2Q9XA").toString()).doesNotContain("K7M2Q9XA");
    }

    private static void assertRefused(Object raw, FieldError.Code code) {
        assertThatExceptionOfType(InvalidFields.class).as("%s", raw)
                .isThrownBy(() -> TypedCode.of(raw))
                .satisfies(e -> assertThat(e.errors()).containsExactly(new FieldError("code", code)));
    }
}
