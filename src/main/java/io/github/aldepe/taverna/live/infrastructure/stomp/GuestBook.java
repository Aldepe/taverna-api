package io.github.aldepe.taverna.live.infrastructure.stomp;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Logbook;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import io.github.aldepe.taverna.shared.Logbook.Line;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/** Opening a campaign is what counts as coming in, because the sessions last for weeks. */
@Component
class GuestBook implements HandshakeInterceptor {

    private final Logbook logbook;

    GuestBook(Logbook logbook) {
        this.logbook = logbook;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler handler,
            Map<String, Object> attributes) {
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler, Exception refusal) {
        var who = request.getPrincipal();
        if (refusal == null && who != null) {
            logbook.write(Line.of(Happening.CAME_IN, new AccountId(UUID.fromString(who.getName()))));
        }
    }
}
