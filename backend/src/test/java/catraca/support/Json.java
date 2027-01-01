package catraca.support;

import java.net.http.HttpResponse;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public final class Json {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private Json() {
    }

    public static JsonNode body(HttpResponse<String> response) {
        return MAPPER.readTree(response.body());
    }

    public static String registration(String name, String email, String password) {
        return MAPPER.createObjectNode().put("name", name).put("email", email).put("password", password).toString();
    }
}
