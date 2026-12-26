package com.adstream;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CatalogApiIT {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("adstream.security.admin-password", () -> "integration-admin-password");
        registry.add("adstream.security.viewer-password", () -> "integration-viewer-password");
        registry.add("adstream.security.jwt-secret", () -> "aW50ZWdyYXRpb24tdGVzdC1vbmx5LXNlY3JldC1ieXRlcyE=");
    }

    @LocalServerPort
    int port;

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Test
    void requiresAValidTokenAndTheCorrectScope() throws Exception {
        assertThat(send("GET", "/actuator/health", null, null).statusCode()).isEqualTo(200);
        var missing = send("GET", "/api/v1/advertisers", null, null);
        assertThat(missing.statusCode()).isEqualTo(401);
        assertThat(missing.headers().firstValue("Content-Type")).hasValueSatisfying(
                value -> assertThat(value).startsWith("application/problem+json"));
        assertThat(api("GET", "advertisers", "bad-token", null).statusCode()).isEqualTo(401);
        var invalidLogin = api("POST", "auth/token", null, """
                {"username":"admin","password":"wrong"}
                """);
        assertThat(invalidLogin.statusCode()).isEqualTo(401);

        String viewer = login("viewer");
        assertThat(api("GET", "publishers", viewer, null).statusCode()).isEqualTo(200);
        assertThat(api("POST", "publishers", viewer, "{}").statusCode()).isEqualTo(403);
        String[] segments = viewer.split("\\.");
        String signature = segments[2];
        segments[2] = (signature.startsWith("A") ? "B" : "A") + signature.substring(1);
        assertThat(api("GET", "publishers", String.join(".", segments), null).statusCode()).isEqualTo(401);
    }

    @Test
    void createsUpdatesListsAndDeletesTheCatalog() throws Exception {
        String admin = login("admin");
        String advertiser = create("advertisers", admin, """
                {"name":"Acme","contactEmail":"sales@ACME.example"}
                """, "id");
        String publisher = create("publishers", admin, """
                {"name":"The Daily","domain":"DAILY.example"}
                """, "id");
        String campaignBody = """
                {"advertiserId":"%s","name":"Launch","status":"DRAFT","startAt":"2027-01-01T00:00:00Z",
                 "endAt":"2027-02-01T00:00:00Z","bidCpmMicros":4000000,"targetCountry":"IN","targetDevice":"MOBILE"}
                """.formatted(advertiser);
        String campaign = create("campaigns", admin, campaignBody, "id");
        String creativeBody = """
                {"campaignId":"%s","name":"Banner","imageUrl":"https://example.com/banner.png",
                 "destinationUrl":"https://example.com/landing","width":300,"height":250}
                """.formatted(campaign);
        String creative = create("creatives", admin, creativeBody, "id");
        String budgetBody = """
                {"campaignId":"%s","limits":{"totalMicros":10000000,"dailyLimitMicros":2000000}}
                """.formatted(campaign);
        var first = client.sendAsync(request("POST", "/api/v1/budgets", admin, budgetBody),
                HttpResponse.BodyHandlers.ofString());
        var second = client.sendAsync(request("POST", "/api/v1/budgets", admin, budgetBody),
                HttpResponse.BodyHandlers.ofString());
        assertThat(new int[] {first.get().statusCode(), second.get().statusCode()})
                .containsExactlyInAnyOrder(201, 409);

        assertThat(field(api("GET", "advertisers/" + advertiser, admin, null), "contactEmail"))
                .isEqualTo("sales@acme.example");
        assertThat(field(api("GET", "publishers/" + publisher, admin, null), "domain"))
                .isEqualTo("daily.example");
        assertThat(field(api("GET", "campaigns/" + campaign, admin, null), "status")).isEqualTo("DRAFT");
        assertThat(field(api("GET", "creatives/" + creative, admin, null), "width")).isEqualTo(300);
        assertThat(field(api("GET", "budgets/" + campaign, admin, null), "spentMicros")).isEqualTo(0);

        assertThat(field(api("PUT", "advertisers/" + advertiser, admin,
                """
                {"name":"Acme Media","contactEmail":"sales@acme.example"}
                """), "name")).isEqualTo("Acme Media");
        assertThat(field(api("PUT", "publishers/" + publisher, admin,
                """
                {"name":"Daily News","domain":"daily.example"}
                """), "name")).isEqualTo("Daily News");
        assertThat(field(api("PUT", "campaigns/" + campaign, admin,
                campaignBody.replace("DRAFT", "ACTIVE")), "status")).isEqualTo("ACTIVE");
        assertThat(field(api("PUT", "creatives/" + creative, admin,
                creativeBody.replace("Banner", "New banner")), "name")).isEqualTo("New banner");
        assertThat(field(api("PUT", "budgets/" + campaign, admin,
                """
                {"totalMicros":9000000,"dailyLimitMicros":1000000}
                """), "totalMicros")).isEqualTo(9000000);
        for (String resource : new String[] {"advertisers", "publishers", "campaigns", "creatives", "budgets"}) {
            assertThat(field(api("GET", resource + "?size=1", admin, null), "totalElements")).isEqualTo(1);
        }

        assertThat(api("DELETE", "advertisers/" + advertiser, admin, null).statusCode()).isEqualTo(409);
        assertThat(api("DELETE", "campaigns/" + campaign, admin, null).statusCode()).isEqualTo(409);
        for (String resource : new String[] {"budgets/" + campaign, "creatives/" + creative,
                "campaigns/" + campaign, "advertisers/" + advertiser, "publishers/" + publisher}) {
            assertThat(api("DELETE", resource, admin, null).statusCode()).isEqualTo(204);
            assertThat(api("GET", resource, admin, null).statusCode()).isEqualTo(404);
        }
    }

    @Test
    void returnsProblemDetailsForInvalidRequests() throws Exception {
        String admin = login("admin");
        var invalid = api("POST", "advertisers", admin, """
                {"name":"","contactEmail":"invalid"}
                """);
        assertThat(invalid.statusCode()).isEqualTo(400);
        java.util.List<String> fields = JsonPath.read(invalid.body(), "$.errors[*].field");
        assertThat(fields).containsExactlyInAnyOrder("name", "contactEmail");
        assertThat(api("GET", "publishers?size=101", admin, null).statusCode()).isEqualTo(400);
        assertThat(api("GET", "publishers/invalid-uuid", admin, null).statusCode()).isEqualTo(400);
        assertThat(api("POST", "publishers", admin, "{").statusCode()).isEqualTo(400);
        assertThat(api("POST", "budgets", admin, """
                {"campaignId":"%s","limits":{"totalMicros":100,"dailyLimitMicros":10}}
                """.formatted(UUID.randomUUID())).statusCode()).isEqualTo(404);
    }

    private String login(String username) throws Exception {
        var result = api("POST", "auth/token", null, """
                {"username":"%s","password":"integration-%s-password"}
                """.formatted(username, username));
        assertThat(result.statusCode()).isEqualTo(200);
        assertThat(result.headers().firstValue("Cache-Control")).contains("no-store");
        return (String) field(result, "accessToken");
    }

    private String create(String resource, String token, String body, String idField) throws Exception {
        var result = api("POST", resource, token, body);
        assertThat(result.statusCode()).as(result.body()).isEqualTo(201);
        String id = (String) field(result, idField);
        assertThat(result.headers().firstValue("Location")).hasValueSatisfying(
                value -> assertThat(value).endsWith("/api/v1/" + resource + "/" + id));
        return id;
    }

    private static Object field(HttpResponse<String> response, String name) {
        return JsonPath.read(response.body(), "$." + name);
    }

    private HttpResponse<String> api(String method, String resource, String token, String body) throws Exception {
        return send(method, "/api/v1/" + resource, token, body);
    }

    private HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        return client.send(request(method, path, token, body), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest request(String method, String path, String token, String body) {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        return request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build();
    }
}
