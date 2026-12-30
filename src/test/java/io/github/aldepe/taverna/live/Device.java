package io.github.aldepe.taverna.live;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.Browser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A browser with the table open. It speaks STOMP by hand, so that a test can see exactly what arrives, and also send
 * what no honest browser would.
 */
public final class Device implements AutoCloseable, WebSocket.Listener {

    private static final JsonMapper JSON = JsonMapper.shared();
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final int PATIENCE = 10;

    public record Frame(String command, Map<String, String> headers, String body) {}

    private final BlockingQueue<Frame> replies = new LinkedBlockingQueue<>();
    private final BlockingQueue<JsonNode> news = new LinkedBlockingQueue<>();
    private final BlockingQueue<JsonNode> characters = new LinkedBlockingQueue<>();
    /** Each command has its own, because somebody can ask for two things at the same time. */
    private final Map<String, BlockingQueue<JsonNode>> answers = new ConcurrentHashMap<>();

    private final CompletableFuture<Integer> closed = new CompletableFuture<>();
    /** Every word that has got to this device. */
    private final List<String> everything = new CopyOnWriteArrayList<>();

    private final StringBuilder unfinished = new StringBuilder();
    private final WebSocket connection;

    private Device(Browser browser, int port, Map<String, String> headers) {
        var builder = HTTP.newWebSocketBuilder().header("Cookie", cookiesOf(browser));
        headers.forEach(builder::header);
        this.connection = builder.buildAsync(URI.create("ws://localhost:" + port + "/api/v1/live"), this)
                .join();
    }

    /** Only the connection. It fails when the server does not even open it. */
    public static Device plug(Browser browser, int port, Map<String, String> headers) {
        return new Device(browser, port, headers);
    }

    /** What the web does: it says who it is and listens to its two queues. */
    public static Device of(Browser browser, int port) throws Exception {
        var device = plug(browser, port, Map.of());
        device.write("CONNECT", Map.of("accept-version", "1.2", "X-XSRF-TOKEN", token(browser)), "");
        assertThat(device.reply().command()).isEqualTo("CONNECTED");
        device.write("SUBSCRIBE", Map.of("id", "news", "destination", "/user/queue/news"), "");
        device.write("SUBSCRIBE", Map.of("id", "answers", "destination", "/user/queue/answers"), "");
        return device;
    }

    public static String token(Browser browser) {
        return browser.cookies().get("XSRF-TOKEN");
    }

    /** The simulated requests give another name to the cookie of the session. */
    private static String cookiesOf(Browser browser) {
        return browser.cookies().entrySet().stream()
                .map(cookie -> (cookie.getKey().equals("XSRF-TOKEN") ? "XSRF-TOKEN" : "taverna_session") + "="
                        + cookie.getValue())
                .collect(Collectors.joining("; "));
    }

    public Device enter(String campaign) throws Exception {
        assertThat(ask("/app/campaigns/" + campaign + "/enter", Map.of())
                        .get("done")
                        .asBoolean())
                .isTrue();
        return this;
    }

    /** Sends a command and waits for its answer. */
    public JsonNode ask(String destination, Object body) throws Exception {
        var id = UUID.randomUUID().toString();
        send(destination, Map.of("command-id", id), body);
        var answer = answersTo(id).poll(PATIENCE, TimeUnit.SECONDS);
        assertThat(answer).as("the answer to %s", body).isNotNull();
        return answer;
    }

    private BlockingQueue<JsonNode> answersTo(String command) {
        return answers.computeIfAbsent(command, id -> new LinkedBlockingQueue<>());
    }

    /** Without waiting for any answer. */
    public void tell(String destination, Object body) {
        send(destination, Map.of(), body);
    }

    private void send(String destination, Map<String, String> more, Object body) {
        var headers = new HashMap<>(more);
        headers.put("destination", destination);
        headers.put("content-type", "application/json");
        write("SEND", headers, JSON.writeValueAsString(body));
    }

    public void write(String command, Map<String, String> headers, String body) {
        var frame = new StringBuilder(command).append('\n');
        headers.forEach(
                (name, value) -> frame.append(name).append(':').append(value).append('\n'));
        synchronized (connection) {
            try {
                connection
                        .sendText(frame.append('\n').append(body).append('\0'), true)
                        .join();
            } catch (CompletionException closing) {
                assertThat(closing).hasCauseInstanceOf(IOException.class);
            }
        }
    }

    public Frame reply() throws Exception {
        var reply = replies.poll(PATIENCE, TimeUnit.SECONDS);
        assertThat(reply).as("a reply of the server").isNotNull();
        return reply;
    }

    /** The next thing that it hears about the table. Who comes and goes is apart. */
    public JsonNode hears() throws Exception {
        while (true) {
            var message = next();
            if (!message.get("type").asString().equals("PEOPLE")) {
                return message;
            }
        }
    }

    public JsonNode hears(String type) throws Exception {
        var message = hears();
        assertThat(message.get("type").asString()).as("%s", message).isEqualTo(type);
        return message;
    }

    /** The next thing that it hears about a character. It is apart too, because it comes besides what happens on a map. */
    public JsonNode hearsOfACharacter() throws Exception {
        var message = characters.poll(PATIENCE, TimeUnit.SECONDS);
        assertThat(message).as("something about a character").isNotNull();
        return message;
    }

    /** Waits for the list of people that has these ones here, because it can come several times. */
    public void seesHere(String... names) throws Exception {
        List<String> here;
        do {
            var message = next();
            here = message.get("type").asString().equals("PEOPLE")
                    ? message.get("people")
                            .valueStream()
                            .filter(person -> person.get("here").asBoolean())
                            .map(person -> person.get("name").asString())
                            .toList()
                    : List.of();
        } while (!here.equals(List.of(names)));
    }

    private JsonNode next() throws Exception {
        var message = news.poll(PATIENCE, TimeUnit.SECONDS);
        assertThat(message).as("something to hear").isNotNull();
        return message;
    }

    public String everything() {
        return String.join("\n", everything);
    }

    public int closedWith() throws Exception {
        return closed.get(PATIENCE, TimeUnit.SECONDS);
    }

    public boolean isClosed() {
        return closed.isDone();
    }

    /** As when the Wi-Fi fails or somebody closes the lid. */
    public void vanish() {
        connection.abort();
    }

    @Override
    public void close() {
        connection.abort();
    }

    @Override
    public CompletionStage<?> onText(WebSocket socket, CharSequence text, boolean last) {
        unfinished.append(text);
        if (last) {
            receive(unfinished.toString());
            unfinished.setLength(0);
        }
        socket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
        closed.complete(code);
        return null;
    }

    @Override
    public void onError(WebSocket socket, Throwable error) {
        closed.completeExceptionally(error);
    }

    private BlockingQueue<JsonNode> queueOf(String subscription, JsonNode message) {
        if (!subscription.equals("news")) {
            return answersTo(message.get("command").asString());
        }
        return message.get("type").asString().startsWith("CHARACTER") ? characters : news;
    }

    private void receive(String text) {
        if (text.isBlank()) {
            // Only a heartbeat.
            return;
        }
        everything.add(text);
        var parts = text.replace("\0", "").split("\n\n", 2);
        var lines = parts[0].split("\n");
        var headers = List.of(lines).subList(1, lines.length).stream()
                .collect(Collectors.toMap(
                        line -> line.substring(0, line.indexOf(':')), line -> line.substring(line.indexOf(':') + 1)));
        if (!lines[0].equals("MESSAGE")) {
            replies.add(new Frame(lines[0], headers, parts[1]));
        } else {
            var message = JSON.readTree(parts[1]);
            queueOf(headers.get("subscription"), message).add(message);
        }
    }
}
