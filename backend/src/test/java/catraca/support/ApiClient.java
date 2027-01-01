package catraca.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleResponse;
import com.atlassian.oai.validator.report.SimpleValidationReportFormat;
import com.atlassian.oai.validator.report.ValidationReport;

/**
 * Talks to the running server the way a browser does, keeping cookies and sending the CSRF token back, or the way a
 * partner does, with the key and neither of those.
 * Every response is checked against the OpenAPI file that declares its route.
 */
public final class ApiClient {

    public static final String SESSION = "/api/internal/session";
    public static final String ACCOUNTS = "/api/internal/accounts";
    public static final String ORGANIZER_PROFILE = "/api/internal/organizer/profile";

    public static final String SHOWCASE = "/api/internal/events";
    public static final String ORGANIZER_EVENTS = "/api/internal/organizer/events";
    public static final String TICKETS = "/api/internal/tickets";

    public static final String PARTNER_EVENTS = "/api/partner/events";
    public static final String PARTNER_TICKETS = "/api/partner/tickets";

    private static final String UNDECLARED_ROUTE = "validation.request.path.missing";
    private static final List<OpenApiInteractionValidator> CONTRACTS = contracts();

    private final HttpClient http = HttpClient.newHttpClient();
    private final String baseUrl;
    /** Null for whoever is not a partner. */
    private final String apiKey;
    /** Concurrent because a burst sends many requests of the same person at once. */
    private final Map<String, String> cookies = new ConcurrentHashMap<>();

    public ApiClient(int port) {
        this(port, null);
    }

    private ApiClient(int port, String apiKey) {
        this.baseUrl = "http://localhost:" + port;
        this.apiKey = apiKey;
    }

    public static ApiClient partner(int port, String apiKey) {
        return new ApiClient(port, apiKey);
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

    /** @param contentType null to leave the header out */
    public HttpResponse<String> postWithoutCsrf(String path, String contentType, String body) {
        return send("POST", path, contentType, body, false);
    }

    public HttpResponse<String> post(String path) {
        return send("POST", path, null, null, true);
    }

    public HttpResponse<String> putJson(String path, String json) {
        return send("PUT", path, "application/json", json, true);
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
        if (apiKey != null) {
            request.header("X-Api-Key", apiKey);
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
        List<ValidationReport> reports = CONTRACTS.stream()
                .map(contract -> contract.validateResponse(path, Request.Method.valueOf(method), actual.build()))
                .filter(report -> report.getMessages().stream()
                        .noneMatch(message -> message.getKey().equals(UNDECLARED_ROUTE)))
                .toList();
        assertThat(reports).as("OpenAPI files that declare %s", path).hasSize(1);
        assertThat(reports.getFirst().hasErrors())
                .as(() -> method + " " + path + " broke the contract: "
                        + SimpleValidationReportFormat.getInstance().apply(reports.getFirst()) + "\n" + response.body())
                .isFalse();
    }

    private static List<OpenApiInteractionValidator> contracts() {
        try (Stream<Path> files = Files.list(Path.of("../api"))) {
            return files.filter(file -> file.toString().endsWith(".yaml"))
                    .map(file -> OpenApiInteractionValidator.createForSpecificationUrl(file.toUri().toString()).build())
                    .toList();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
