package io.github.aldepe.taverna.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.live.Device;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Somebody who comes from the Internet. What they send arrives through a tunnel that runs in the PC of Taverna, and the
 * tunnel says who they are, how they came in and which address they have asked for.
 */
@IntegrationTest
class FromOutsideTest {

    private static final String PUBLIC_NAME = "taverna.example.net";

    @Autowired
    People people;

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    private static Map<String, String> through(String address) {
        return Map.of("X-Forwarded-For", address, "X-Forwarded-Proto", "https", "X-Forwarded-Host", PUBLIC_NAME);
    }

    private HttpResponse<String> get(String path, Map<String, String> headers) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        headers.forEach(request::header);
        return http.send(request.build(), BodyHandlers.ofString());
    }

    private HttpResponse<String> signIn(String email, String address) throws Exception {
        var csrf =
                cookie(get("/api/v1/session", through(address)), "XSRF-TOKEN").split("[=;]")[1];
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/session"))
                .header("Cookie", "XSRF-TOKEN=" + csrf)
                .header("X-XSRF-TOKEN", csrf)
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("""
                        {"email": "%s", "password": "%s"}""".formatted(email, People.PASSWORD)));
        through(address).forEach(request::header);
        return http.send(request.build(), BodyHandlers.ofString());
    }

    private static String cookie(HttpResponse<?> response, String name) {
        return response.headers().allValues("Set-Cookie").stream()
                .filter(cookie -> cookie.startsWith(name + "="))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void theirCookiesOnlyTravelWithEncryption() throws Exception {
        var signedIn = signIn(people.account("Nerea").email().value(), "203.0.113.1");

        assertThat(signedIn.statusCode()).isEqualTo(200);
        assertThat(cookie(signedIn, "taverna_session")).contains("; Secure");
        assertThat(cookie(get("/api/v1/session", through("203.0.113.1")), "XSRF-TOKEN"))
                .contains("; Secure");
        assertThat(signedIn.headers().firstValue("Strict-Transport-Security")).isPresent();
        // On the PC itself there is no encryption, and the browser would throw them away.
        assertThat(cookie(get("/api/v1/session", Map.of()), "XSRF-TOKEN")).doesNotContain("Secure");
    }

    @Test
    void eachOneHasTheirOwnAttempts() throws Exception {
        for (var i = 0; i < 60; i++) {
            signIn("nobody" + i + "@example.com", "203.0.113.2");
        }

        assertThat(signIn("nobody@example.com", "203.0.113.2").statusCode()).isEqualTo(429);
        assertThat(signIn("nobody@example.com", "203.0.113.3").statusCode()).isNotEqualTo(429);
    }

    /** The one that the tunnel has written is the last one. The others come from whoever is calling. */
    @Test
    void nobodyChoosesWhoTheyAre() throws Exception {
        for (var i = 0; i < 60; i++) {
            signIn("nobody" + i + "@example.com", "198.51.100." + i + ", 203.0.113.4");
        }

        assertThat(signIn("nobody@example.com", "127.0.0.1, 203.0.113.4").statusCode())
                .isEqualTo(429);
    }

    @Test
    void theTableOpensFromItsPublicAddressAndFromNoOther() throws Exception {
        var jon = people.signedIn("Jon");
        jon.get("/api/v1/session");
        var headers = new HashMap<>(through("203.0.113.5"));

        headers.put("Origin", "https://" + PUBLIC_NAME);
        try (var device = Device.plug(jon, port, headers)) {
            assertThat(device).isNotNull();
        }

        headers.put("Origin", "https://another.example.net");
        assertThatThrownBy(() -> Device.plug(jon, port, headers)).rootCause().hasMessageContaining("403");
    }

    @Test
    void theFilesTravelCompressed() throws Exception {
        var plain = get("/api/v1/status", Map.of("Accept-Encoding", "gzip"));
        assertThat(plain.headers().firstValue("Content-Encoding"))
                .as("it is not worth it for something so small")
                .isEmpty();

        var page = get("/v3/api-docs", Map.of("Accept-Encoding", "gzip"));
        assertThat(page.headers().firstValue("Content-Encoding")).contains("gzip");
    }

    @Test
    void noSearchEngineKeepsIt() throws Exception {
        assertThat(get("/entrar", through("203.0.113.6")).headers().firstValue("X-Robots-Tag"))
                .contains("noindex");
    }
}
