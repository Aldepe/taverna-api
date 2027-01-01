package io.github.aldepe.taverna.status.infrastructure.gauges;

import io.github.aldepe.taverna.status.application.LookFromOutside;
import io.github.aldepe.taverna.status.application.OutsidePort;
import io.github.aldepe.taverna.status.domain.Outside;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

/**
 * Comes in as anybody else would. In this PC the name may lead straight to Taverna, without going out, so the place where
 * the others find it is asked on a web page.
 */
@Component
@ConditionalOnBooleanProperty("taverna.internet")
class FromOutside implements OutsidePort {

    private static final Logger LOG = LoggerFactory.getLogger(FromOutside.class);

    private static final URI WHO_KNOWS_THE_NAMES = URI.create("https://1.1.1.1/dns-query");
    private static final Pattern PLACE = Pattern.compile("\"data\"\\s*:\\s*\"(\\d+\\.\\d+\\.\\d+\\.\\d+)\"");
    private static final Duration PATIENCE = Duration.ofSeconds(15);
    private static final int HTTPS = 443;

    private final HttpClient web =
            HttpClient.newBuilder().connectTimeout(PATIENCE).build();
    private final String name;
    private final Clock clock;
    private volatile Outside last;

    FromOutside(@Value("${taverna.public-url}") URI address, Clock clock) {
        this.name = address.getHost();
        this.clock = clock;
    }

    @Bean
    static LookFromOutside lookFromOutside(OutsidePort outside, Clock clock) {
        return new LookFromOutside(outside, clock);
    }

    @Override
    public Optional<Outside> last() {
        return Optional.ofNullable(last);
    }

    @Override
    public void tryIt() {
        var at = clock.instant();
        last = new Outside(at, comeIn());
    }

    private OptionalInt comeIn() {
        try {
            var place = placeOf(name);
            if (place.isPresent()) {
                var asked = System.nanoTime();
                if (answers(place.get())) {
                    return OptionalInt.of((int) TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - asked));
                }
            }
            LOG.warn("Nobody can come in from the Internet: {}", place.isPresent() ? "no answer" : "no such name");
        } catch (IOException error) {
            LOG.warn("Nobody can come in from the Internet: {}", error.toString());
        } catch (InterruptedException closing) {
            Thread.currentThread().interrupt();
        }
        return OptionalInt.empty();
    }

    private Optional<InetAddress> placeOf(String who) throws IOException, InterruptedException {
        var question = HttpRequest.newBuilder(URI.create(WHO_KNOWS_THE_NAMES + "?type=A&name=" + who))
                .header("Accept", "application/dns-json")
                .timeout(PATIENCE)
                .build();
        var found = PLACE.matcher(web.send(question, BodyHandlers.ofString()).body());
        return found.find() ? Optional.of(InetAddress.getByName(found.group(1))) : Optional.empty();
    }

    /** By hand, because an HTTP client always looks for the name by itself. */
    private boolean answers(InetAddress place) throws IOException {
        try (var open = new Socket()) {
            open.connect(new InetSocketAddress(place, HTTPS), (int) PATIENCE.toMillis());
            open.setSoTimeout((int) PATIENCE.toMillis());
            var secrets = (SSLSocketFactory) SSLSocketFactory.getDefault();
            try (var safe = (SSLSocket) secrets.createSocket(open, name, HTTPS, true)) {
                var rules = safe.getSSLParameters();
                rules.setEndpointIdentificationAlgorithm("HTTPS");
                safe.setSSLParameters(rules);
                safe.getOutputStream()
                        .write(("GET /api/v1/status HTTP/1.1\r\nHost: " + name + "\r\nConnection: close\r\n\r\n")
                                .getBytes(StandardCharsets.US_ASCII));
                var answer = new BufferedReader(new InputStreamReader(safe.getInputStream(), StandardCharsets.UTF_8));
                var first = answer.readLine();
                return first != null && first.contains(" 200");
            }
        }
    }
}
