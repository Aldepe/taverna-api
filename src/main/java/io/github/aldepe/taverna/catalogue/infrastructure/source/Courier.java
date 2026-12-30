package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.ProviderException;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Asks things to a server that is free for everybody, so it does it slowly.
 *
 * <p>The address is always the one of the settings: nothing that the server answers can lead to another one.
 */
final class Courier {

    private static final Duration TIME_TO_CONNECT = Duration.ofSeconds(5);
    private static final Duration TIME_TO_ANSWER = Duration.ofSeconds(30);
    private static final Duration BETWEEN_TWO = Duration.ofMillis(100);
    private static final int MOST_BYTES = 2 * 1024 * 1024;
    private static final int OK = 200;

    private final URI address;
    private final JsonMapper mapper;
    private final HttpClient client;

    Courier(URI address, JsonMapper mapper) {
        this.address = address;
        this.mapper = mapper;
        this.client = HttpClient.newBuilder()
                .followRedirects(Redirect.NEVER)
                .connectTimeout(TIME_TO_CONNECT)
                .build();
    }

    JsonNode get(String what) {
        var request = HttpRequest.newBuilder(address.resolve(what))
                .timeout(TIME_TO_ANSWER)
                .header("Accept", "application/json")
                .header("User-Agent", "Taverna")
                .build();
        try {
            Thread.sleep(BETWEEN_TWO);
            var answer = client.send(request, BodyHandlers.ofInputStream());
            try (var body = answer.body()) {
                if (answer.statusCode() != OK) {
                    throw new ProviderException(
                            SourceTrouble.REFUSED, what + " has answered " + answer.statusCode(), null);
                }
                return mapper.readTree(body.readNBytes(MOST_BYTES));
            }
        } catch (JacksonException e) {
            throw new ProviderException(SourceTrouble.NOT_UNDERSTOOD, what + " is not JSON", e);
        } catch (IOException e) {
            throw new ProviderException(SourceTrouble.UNREACHABLE, what + " does not answer", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ProviderException(SourceTrouble.INTERRUPTED, "The application is closing", e);
        }
    }
}
