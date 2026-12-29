package io.github.aldepe.taverna;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.web.client.RestClient;

/** Reads what Taverna has sent to somebody. */
public class Mailbox {

    private static final Pattern LINK = Pattern.compile("http\\S+");
    private static final Duration PATIENCE = Duration.ofSeconds(10);

    private final RestClient server;

    Mailbox(String address) {
        this.server = RestClient.create(address);
    }

    public record Message(String ID, String Subject, String Text, String HTML) {

        public String link() {
            var link = LINK.matcher(Text);
            if (!link.find()) {
                throw new AssertionError("There is no link in: " + Text);
            }
            return link.group();
        }

        /** What comes after the #, without the invitation. */
        public String secret() {
            return link().split("#")[1].split("\\.")[0];
        }
    }

    public int countFor(String email) {
        return search(email).size();
    }

    /** The last message, which may still be on its way. */
    public Message lastFor(String email) {
        return waitFor(email, 1);
    }

    public Message waitFor(String email, int messages) {
        var deadline = Instant.now().plus(PATIENCE);
        while (Instant.now().isBefore(deadline)) {
            var found = search(email);
            if (found.size() >= messages) {
                return server.get()
                        .uri("/api/v1/message/{id}", found.getFirst().ID())
                        .retrieve()
                        .body(Message.class);
            }
            pause();
        }
        throw new AssertionError("Nothing arrived for " + email);
    }

    /** The newest one comes first. */
    private List<Message> search(String email) {
        return server.get()
                .uri("/api/v1/search?query={query}", "to:\"" + email + "\"")
                .retrieve()
                .body(Found.class)
                .messages();
    }

    private static void pause() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException stop) {
            Thread.currentThread().interrupt();
            throw new AssertionError(stop);
        }
    }

    private record Found(List<Message> messages) {}
}
