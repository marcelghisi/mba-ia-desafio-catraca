package catraca.accounts.api;

import static catraca.support.ApiClient.ACCOUNTS;
import static catraca.support.ApiClient.SESSION;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

import catraca.support.ApiClient;
import catraca.support.Json;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class RegisterApiTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient db;

    ApiClient client;

    @BeforeEach
    void openPage() {
        client = ApiClient.visitor(port);
    }

    @Test
    void registersAndMatchesContract() {
        String id = UUID.randomUUID().toString();

        HttpResponse<String> response = client.postJson(ACCOUNTS,
                Json.registration(" Pessoa Teste ", "Novo." + id + "@Example.com", "uma-senha"));

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode body = Json.body(response);
        assertThat(body.get("name").asString()).isEqualTo("Pessoa Teste");
        assertThat(body.get("email").asString()).isEqualTo("novo." + id + "@example.com");
        assertThat(body.get("role").asString()).isEqualTo("PARTICIPANT");
        assertThat(response.body()).doesNotContain("uma-senha").doesNotContain("$2");
        assertThat(Json.body(client.get(SESSION)).get("authenticated").asBoolean()).isFalse();
        assertThat(storedHash("novo." + id + "@example.com")).startsWith("$2").doesNotContain("uma-senha");
    }

    @Test
    void ignoresRequestedRole() {
        String email = uniqueEmail();

        HttpResponse<String> response = client.postJson(ACCOUNTS,
                "{\"name\":\"Ana\",\"email\":\"" + email + "\",\"password\":\"x\",\"role\":\"ORGANIZER\"}");

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(Json.body(response).get("role").asString()).isEqualTo("PARTICIPANT");
        assertThat(db.sql("SELECT role FROM accounts WHERE email = ?").param(email).query(String.class).single())
                .isEqualTo("PARTICIPANT");
    }

    @ParameterizedTest
    @CsvSource(value = {
            "'' | rejeitado@example.com | x | name | required",
            "Ana | '' | x | email | required",
            "Ana | rejeitado@example.com | '' | password | required",
            "Ana | sem-arroba.example.com | x | email | malformed",
            "Ana | a@b | x | email | malformed",
            "Ana | a b@example.com | x | email | malformed"}, delimiter = '|')
    void rejectsInvalidFields(String name, String email, String password, String field, String code) {
        HttpResponse<String> response = client.postJson(ACCOUNTS, Json.registration(name, email, password));

        assertThat(response.statusCode()).isEqualTo(422);
        JsonNode body = Json.body(response);
        assertThat(body.get("error").asString()).isEqualTo("invalid_request");
        assertThat(body.get("fields").toString())
                .isEqualTo("[{\"field\":\"" + field + "\",\"code\":\"" + code + "\"}]");
        assertThat(rowsWith("rejeitado@example.com")).isZero();
    }

    @Test
    void pointsAtEveryInvalidFieldAtOnce() {
        HttpResponse<String> response = client.postJson(ACCOUNTS, "{\"email\":\"sem-arroba\"}");

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(Json.body(response).get("fields").valueStream().map(f -> f.get("field").asString()))
                .containsExactly("name", "email", "password");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "[]", "null", "{\"name\":{}}"})
    void rejectsUnreadableBody(String body) {
        HttpResponse<String> response = client.postJson(ACCOUNTS, body);

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(Json.body(response).get("error").asString()).isEqualTo("invalid_request");
    }

    @Test
    void rejectsRegisteredEmailWithoutTouchingTheAccount() {
        String email = uniqueEmail();
        client.postJson(ACCOUNTS, Json.registration("Ana", email, "primeira"));
        String hash = storedHash(email);

        HttpResponse<String> response = client.postJson(ACCOUNTS,
                Json.registration("Bia", email.toUpperCase(), "segunda"));

        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(response.body()).isEqualTo("{\"error\":\"email_already_registered\"}");
        assertThat(rowsWith(email)).isEqualTo(1);
        assertThat(storedHash(email)).isEqualTo(hash);
    }

    @Test
    void concurrentDuplicatesCreateOneAccount() throws Exception {
        String email = uniqueEmail();
        int simultaneous = 10;
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();

        try (var threads = Executors.newFixedThreadPool(simultaneous)) {
            List<Future<Integer>> responses = new ArrayList<>();
            for (int i = 0; i < simultaneous; i++) {
                ApiClient each = ApiClient.visitor(port);
                responses.add(threads.submit(() -> {
                    start.await();
                    return each.postJson(ACCOUNTS, Json.registration("Ana", email, "x")).statusCode();
                }));
            }
            start.countDown();
            for (Future<Integer> response : responses) {
                statuses.add(response.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(1);
        assertThat(rowsWith(email)).isEqualTo(1);
    }

    @Test
    void rejectsMutationWithoutCsrfToken() {
        String email = uniqueEmail();

        HttpResponse<String> response = client.postJsonWithoutCsrf(ACCOUNTS, Json.registration("Ana", email, "x"));

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.body()).isEqualTo("{\"error\":\"forbidden\"}");
        assertThat(rowsWith(email)).isZero();
    }

    private String uniqueEmail() {
        return UUID.randomUUID() + "@example.com";
    }

    private int rowsWith(String email) {
        return db.sql("SELECT count(*) FROM accounts WHERE email = ?").param(email).query(Integer.class).single();
    }

    private String storedHash(String email) {
        return db.sql("SELECT password_hash FROM accounts WHERE email = ?").param(email).query(String.class).single();
    }
}
