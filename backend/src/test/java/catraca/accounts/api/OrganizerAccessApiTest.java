package catraca.accounts.api;

import static catraca.support.ApiClient.ORGANIZER_PROFILE;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

import catraca.support.ApiClient;
import catraca.support.Json;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class OrganizerAccessApiTest {

    @LocalServerPort
    int port;

    @Test
    void organizerAreaByRole() {
        HttpResponse<String> first = profileAs("organizador1");
        assertThat(first.statusCode()).isEqualTo(200);
        assertThat(Json.body(first).get("email").asString()).isEqualTo("organizador1@example.com");

        HttpResponse<String> second = profileAs("organizador2");
        assertThat(second.statusCode()).isEqualTo(200);
        assertThat(Json.body(second).get("email").asString()).isEqualTo("organizador2@example.com");
        assertThat(second.body()).doesNotContain("organizador1");

        HttpResponse<String> participant = profileAs("participante1");
        assertThat(participant.statusCode()).isEqualTo(403);
        assertThat(participant.body()).isEqualTo("{\"error\":\"forbidden\"}");

        HttpResponse<String> visitor = ApiClient.visitor(port).get(ORGANIZER_PROFILE);
        assertThat(visitor.statusCode()).isEqualTo(401);
        assertThat(visitor.body()).isEqualTo("{\"error\":\"unauthenticated\"}");
    }

    private HttpResponse<String> profileAs(String seeded) {
        ApiClient client = ApiClient.visitor(port);
        assertThat(client.login(seeded + "@example.com", seeded).statusCode()).isEqualTo(200);
        return client.get(ORGANIZER_PROFILE);
    }
}
