package catraca.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;

import catraca.accounts.application.SeedAccounts;

@SpringBootTest
class SeedAccountsTest {

    private static final String SEEDED =
            "SELECT * FROM accounts WHERE email LIKE 'organizador_@example.com' OR email = 'participante1@example.com' ORDER BY email";

    @Autowired
    SeedAccounts seed;

    @Autowired
    JdbcClient db;

    @Autowired
    PasswordEncoder encoder;

    @Test
    void startupCreatesTheDocumentedAccounts() {
        assertThat(rows(SEEDED)).extracting(row -> row.get("email"), row -> row.get("name"), row -> row.get("role"))
                .containsExactly(
                        tuple("organizador1@example.com", "organizador1", "ORGANIZER"),
                        tuple("organizador2@example.com", "organizador2", "ORGANIZER"),
                        tuple("participante1@example.com", "participante1", "PARTICIPANT"));
        assertThat(rows("SELECT * FROM accounts WHERE role = 'ORGANIZER'")).hasSize(2);
    }

    @Test
    void seedIsIdempotent() {
        seed.execute();
        List<Map<String, Object>> accounts = rows("SELECT * FROM accounts ORDER BY email");
        List<Map<String, Object>> keys = rows("SELECT * FROM partner_keys");

        seed.execute();

        assertThat(rows("SELECT * FROM accounts ORDER BY email")).isEqualTo(accounts);
        assertThat(rows("SELECT * FROM partner_keys")).isEqualTo(keys).hasSize(1);
    }

    @Test
    void seedStoresOnlyHashes() {
        assertThat(rows(SEEDED)).allSatisfy(row -> {
            String hash = (String) row.get("password_hash");
            assertThat(hash).startsWith("$2").isNotEqualTo(row.get("name"));
            assertThat(encoder.matches((String) row.get("name"), hash)).isTrue();
        });
        // printf parceiro1 | shasum -a 256
        assertThat(rows("SELECT key_hash FROM partner_keys")).containsExactly(Map.of(
                "key_hash", "5de95476cc25eb045dcfc10baa136400ec32d2ad9c64e58886082a9e67dd3738"));
        assertThat(List.of(rows("SELECT * FROM accounts"), rows("SELECT * FROM partner_keys")))
                .allSatisfy(table -> assertThat(table).isNotEmpty().allSatisfy(row -> assertThat(row.values())
                        .noneMatch(value -> String.valueOf(value).toLowerCase().contains("parceiro1"))));
    }

    private List<Map<String, Object>> rows(String sql) {
        return db.sql(sql).query().listOfRows();
    }
}
