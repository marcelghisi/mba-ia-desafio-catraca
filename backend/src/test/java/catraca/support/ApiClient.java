package catraca.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleResponse;
import com.atlassian.oai.validator.report.SimpleValidationReportFormat;

/**
 * Talks to the running server the way a browser does, keeping cookies and sending the CSRF token back.
 * Every response is checked against the OpenAPI file.
 */
public final class ApiClient {

    public static final String SESSION = "/api/internal/session";
    public static final String ACCOUNTS = "/api/internal/accounts";
    public static final String ORGANIZER_PROFILE = "/api/internal/organizer/profile";

    private static final OpenApiInteractionValidator CONTRACT = OpenApiInteractionValidator
            .createForSpecificationUrl(Path.of("../api/accounts.yaml").toUri().toString())
            .build();

    private final HttpClient http = HttpClient.newHttpClient();
    private final String baseUrl;
    private final Map<String, String> cookies = new LinkedHashMap<>();

    public ApiClient(int port) {
        this.baseUrl = "http://localhost:" + port;
    }

    /** A client that already has the CSRF cookie, as any page load gives. */
    public static ApiClient visitor(int port) {
        ApiClient client = new ApiClient(port);
        client.get(SESSION);
        return client;
    }

    public HttpResponse<String> get(String path) {
        return send("GET", path, null, null, false);
    }

    public HttpResponse<String> postJson(String path, String json) {
        return send("POST", path, "application/json", json, true);
    }

    public HttpResponse<String> postJsonWithoutCsrf(String path, String json) {
        return send("POST", path, "application/json", json, false);
    }

    public HttpResponse<String> login(String email, String password) {
        return send("POST", SESSION, "application/x-www-form-urlencoded",
                "email=" + encode(email) + "&password=" + encode(password), true);
    }

    public HttpResponse<String> logout() {
        return send("DELETE", SESSION, null, null, true);
    }

    public String cookie(String name) {
        return cookies.get(name);
    }

    public void setCookie(String name, String value) {
        cookies.put(name, value);
    }

    private HttpResponse<String> send(String method, String path, String contentType, String body, boolean csrf) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body));
        if (contentType != null) {
            request.header("Content-Type", contentType);
        }
        if (!cookies.isEmpty()) {
            request.header("Cookie", cookies.entrySet().stream()
                    .map(cookie -> cookie.getKey() + "=" + cookie.getValue()).collect(Collectors.joining("; ")));
        }
        if (csrf) {
            assertThat(cookies).as("CSRF cookie").containsKey("XSRF-TOKEN");
            request.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
        }
        HttpResponse<String> response = exchange(request.build());
        response.headers().allValues("set-cookie").forEach(this::store);
        assertMatchesContract(method, path, response);
        return response;
    }

    private HttpResponse<String> exchange(HttpRequest request) {
        try {
            return http.send(request, BodyHandlers.ofString());
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }

    private void store(String setCookie) {
        String[] pair = setCookie.split(";", 2)[0].split("=", 2);
        if (pair[1].isEmpty()) {
            cookies.remove(pair[0]);
        } else {
            cookies.put(pair[0], pair[1]);
        }
    }

    private static void assertMatchesContract(String method, String path, HttpResponse<String> response) {
        SimpleResponse.Builder actual = new SimpleResponse.Builder(response.statusCode());
        response.headers().map().forEach((name, values) -> actual.withHeader(name, values));
        if (!response.body().isEmpty()) {
            actual.withBody(response.body());
        }
        var report = CONTRACT.validateResponse(path, Request.Method.valueOf(method), actual.build());
        assertThat(report.hasErrors())
                .as(() -> method + " " + path + " broke the contract: "
                        + SimpleValidationReportFormat.getInstance().apply(report) + "\n" + response.body())
                .isFalse();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
