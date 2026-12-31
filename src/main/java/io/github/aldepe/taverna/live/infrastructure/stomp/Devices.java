package io.github.aldepe.taverna.live.infrastructure.stomp;

import io.github.aldepe.taverna.identity.SessionEnd;
import io.github.aldepe.taverna.identity.SignedInAccount;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;

/** The open connections, to close them when the session they came from ends. */
@Component
class Devices implements SessionEnd {

    /** The web knows that with this one it has to ask for the password, and not to connect again. */
    static final CloseStatus SIGNED_OUT = new CloseStatus(4401, "Signed out");

    private static final Logger LOG = LoggerFactory.getLogger(Devices.class);

    private record Device(WebSocketSession connection, SignedInAccount who) {}

    private final Map<String, Device> open = new ConcurrentHashMap<>();

    WebSocketHandler watching(WebSocketHandler handler) {
        return new WebSocketHandlerDecorator(handler) {
            @Override
            public void afterConnectionEstablished(WebSocketSession connection) throws Exception {
                if (connection.getPrincipal() instanceof Authentication signedIn
                        && signedIn.getPrincipal() instanceof SignedInAccount who) {
                    open.put(connection.getId(), new Device(connection, who));
                }
                super.afterConnectionEstablished(connection);
            }

            @Override
            public void afterConnectionClosed(WebSocketSession connection, CloseStatus status) throws Exception {
                open.remove(connection.getId());
                super.afterConnectionClosed(connection, status);
            }
        };
    }

    @Override
    public void ended(UUID session) {
        open.values().stream()
                .filter(device -> device.who().session().equals(session))
                .forEach(device -> close(device, SIGNED_OUT));
    }

    /** What it says about itself, or nothing when it has just gone. */
    String browserOf(String id) {
        return Optional.ofNullable(open.get(id))
                .map(device -> device.connection().getHandshakeHeaders().getFirst(HttpHeaders.USER_AGENT))
                .orElse("");
    }

    void throwOut(String id) {
        var device = open.get(id);
        if (device != null && device.connection().isOpen()) {
            LOG.warn("A device of {} has been thrown out", device.who().id());
            close(device, CloseStatus.POLICY_VIOLATION);
        }
    }

    private static void close(Device device, CloseStatus why) {
        try {
            device.connection().close(why);
        } catch (IOException error) {
            LOG.debug("It was already closed", error);
        }
    }
}
