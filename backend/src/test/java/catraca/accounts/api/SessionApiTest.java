package catraca.accounts.api;

import static catraca.support.ApiClient.ACCOUNTS;
import static catraca.support.ApiClient.ORGANIZER_PROFILE;
import static catraca.support.ApiClient.SESSION;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

import catraca.support.ApiClient;
import catraca.support.Json;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SessionApiTest {

    private static final String COOKIE = "catraca_session";

    @LocalServerPort
    int port;

    ApiClient client;
    String email;

    @BeforeEach
    void registerSomeone() {
        client = ApiClient.visitor(port);
        email = UUID.randomUUID() + "@example.com";
        assertThat(client.postJson(ACCOUNTS, Json.registration("Ana", email, "a senha çerta")).statusCode())
                .isEqualTo(201);
    }

    @Test
    void visitorHasNoUser() {
        assertThat(client.get(SESSION).body()).isEqualTo("{\"authenticated\":false}");
    }

    @Test
    void loginOpensSessionWithProtectedCookie() {
        HttpResponse<String> response = client.login(email.toUpperCase(), "a senha çerta");

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = Json.body(response);
        assertThat(body.get("authenticated").asBoolean()).isTrue();
        assertThat(body.get("user").get("name").asString()).isEqualTo("Ana");
        assertThat(body.get("user").get("email").asString()).isEqualTo(email);
        assertThat(body.get("user").get("role").asString()).isEqualTo("PARTICIPANT");
        assertThat(response.headers().allValues("set-cookie"))
                .anySatisfy(cookie -> assertThat(cookie).startsWith(COOKIE + "=").contains("HttpOnly", "SameSite=Lax"));
        assertThat(Json.body(client.get(SESSION))).isEqualTo(body);
    }

    @Test
    void sameResponseForUnknownEmailAndWrongPassword() {
        HttpResponse<String> wrongPassword = client.login(email, "errada");

        assertThat(wrongPassword.statusCode()).isEqualTo(401);
        assertThat(wrongPassword.body()).isEqualTo("{\"error\":\"invalid_credentials\"}");
        for (String unknown : new String[] {"ninguem@example.com", "nem-e-mail", "", "a\0@example.com"}) {
            HttpResponse<String> response = client.login(unknown, "qualquer");
            assertThat(response.statusCode()).isEqualTo(wrongPassword.statusCode());
            assertThat(response.body()).isEqualTo(wrongPassword.body());
        }
        assertThat(client.get(SESSION).body()).isEqualTo("{\"authenticated\":false}");
    }

    @Test
    void rotatesSessionIdOnLogin() {
        client.login(email, "a senha çerta");
        String before = client.cookie(COOKIE);

        client.login(email, "a senha çerta");

        assertThat(before).isNotNull();
        assertThat(client.cookie(COOKIE)).isNotNull().isNotEqualTo(before);
        ApiClient withOldCookie = new ApiClient(port);
        withOldCookie.setCookie(COOKIE, before);
        assertThat(withOldCookie.get(SESSION).body()).isEqualTo("{\"authenticated\":false}");
    }

    @Test
    void logoutInvalidatesSession() {
        client.login(email, "a senha çerta");
        String old = client.cookie(COOKIE);
        assertThat(client.get(ORGANIZER_PROFILE).statusCode()).isEqualTo(403);

        HttpResponse<String> response = client.logout();

        assertThat(response.statusCode()).isEqualTo(204);
        assertThat(response.body()).isEmpty();
        ApiClient withOldCookie = new ApiClient(port);
        withOldCookie.setCookie(COOKIE, old);
        assertThat(withOldCookie.get(ORGANIZER_PROFILE).statusCode()).isEqualTo(401);
    }

    @Test
    void canLogInAgainRightAfterLogout() {
        client.login(email, "a senha çerta");
        client.logout();

        assertThat(client.login(email, "a senha çerta").statusCode()).isEqualTo(200);
    }

    @Test
    void logoutWithoutSessionAnswersTheSame() {
        assertThat(client.logout().statusCode()).isEqualTo(204);
    }
}
