package catraca.ticketing.domain;

import static catraca.shared.FieldError.Code.MALFORMED;
import static catraca.shared.FieldError.Code.REQUIRED;
import static catraca.shared.FieldError.Code.TOO_LONG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import catraca.shared.FieldError;
import catraca.shared.InvalidFields;

class BuyerTest {

    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final BuyerEmail EMAIL = BuyerEmail.of("ana@example.com");

    @Test
    void buyerIsEitherAnAccountOrAnEmail() {
        assertThat(new Buyer(ACCOUNT, null)).isEqualTo(new Buyer(ACCOUNT));
        assertThat(new Buyer(null, EMAIL)).isEqualTo(new Buyer(EMAIL));

        assertThatIllegalArgumentException().isThrownBy(() -> new Buyer(ACCOUNT, EMAIL));
        assertThatIllegalArgumentException().isThrownBy(() -> new Buyer(null, null));
    }

    @Test
    void buyerEmailFollowsTheAccountRule() {
        assertThat(BuyerEmail.of("  Ana@Example.COM ").value()).isEqualTo("ana@example.com");

        for (Object malformed : List.of("ana", "ana@", "@example.com", "ana@exemplo", "a na@example.com", 42, true)) {
            assertRefused(malformed, MALFORMED);
        }
        assertRefused("a".repeat(243) + "@example.com", TOO_LONG);
        assertRefused("", REQUIRED);
        assertRefused("  ", REQUIRED);
        assertRefused(null, REQUIRED);
    }

    @Test
    void buyerEmailNeverShowsItself() {
        assertThat(new Buyer(EMAIL).toString()).doesNotContain("ana").doesNotContain("example");
    }

    private static void assertRefused(Object raw, FieldError.Code code) {
        assertThatExceptionOfType(InvalidFields.class).as("%s", raw)
                .isThrownBy(() -> BuyerEmail.of(raw))
                .satisfies(e -> assertThat(e.errors()).containsExactly(new FieldError("buyerEmail", code)));
    }
}
