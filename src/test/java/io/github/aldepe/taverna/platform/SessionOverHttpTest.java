package io.github.aldepe.taverna.platform;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

/** The steps of a browser against a real server, because the simulated one does not configure the cookies. */
@IntegrationTest
class SessionOverHttpTest {

    @Autowired
    People people;

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void signsInWithTheCookiesOfABrowser() throws Exception {
        var email = people.account("Nerea").email().value();

        var first = send(request("/api/v1/session").GET());
        assertThat(first.statusCode()).isEqualTo(200);
        assertThat(first.headers().allValues("Set-Cookie")).noneMatch(cookie -> cookie.startsWith("taverna_session="));
        var csrf = value(first, "XSRF-TOKEN");
        assertThat(cookie(first, "XSRF-TOKEN")).contains("SameSite=Strict").doesNotContain("HttpOnly");

        var body = BodyPublishers.ofString("""
                {"email": "%s", "password": "%s"}""".formatted(email, People.PASSWORD));
        var withoutHeader = send(request("/api/v1/session")
                .header("Cookie", "XSRF-TOKEN=" + csrf)
                .header("Content-Type", "application/json")
                .POST(body));
        assertThat(withoutHeader.statusCode()).isEqualTo(403);

        var signedIn = send(request("/api/v1/session")
                .header("Cookie", "XSRF-TOKEN=" + csrf)
                .header("X-XSRF-TOKEN", csrf)
                .header("Content-Type", "application/json")
                .POST(body));
        assertThat(signedIn.statusCode()).isEqualTo(200);
        // 90 days.
        assertThat(cookie(signedIn, "taverna_session")).contains("HttpOnly", "SameSite=Strict", "Max-Age=7776000");

        var inside = send(request("/api/v1/account/sessions")
                .header("Cookie", "taverna_session=" + value(signedIn, "taverna_session"))
                .GET());
        assertThat(inside.statusCode()).isEqualTo(200);
    }

    @Test
    void theFilesOfTheWebDoNotStartASession() throws Exception {
        var answer = send(request("/anything").GET());

        assertThat(answer.headers().allValues("Set-Cookie")).noneMatch(cookie -> cookie.startsWith("taverna_session="));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return http.send(request.build(), BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private static String cookie(HttpResponse<?> response, String name) {
        return response.headers().allValues("Set-Cookie").stream()
                .filter(cookie -> cookie.startsWith(name + "="))
                .findFirst()
                .orElseThrow();
    }

    private static String value(HttpResponse<?> response, String name) {
        return cookie(response, name).split("[=;]")[1];
    }
}
