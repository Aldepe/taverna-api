package io.github.aldepe.taverna.live.infrastructure.stomp;

import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.live.application.MessengerPort;
import io.github.aldepe.taverna.live.infrastructure.stomp.PresenceMessage.AgainMessage;
import io.github.aldepe.taverna.live.infrastructure.stomp.PresenceMessage.ClosingMessage;
import io.github.aldepe.taverna.live.infrastructure.stomp.PresenceMessage.OutMessage;
import io.github.aldepe.taverna.live.infrastructure.stomp.PresenceMessage.PeopleMessage;
import io.github.aldepe.taverna.platform.Stopwatch;
import io.github.aldepe.taverna.platform.WithTransaction;
import java.time.Instant;
import java.util.List;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;

@Component
class StompMessenger implements MessengerPort {

    private static final String NEWS = "/queue/news";
    static final String NEWS_OF_EACH = "/user" + NEWS;

    private final SimpMessageSendingOperations stomp;
    private final Stopwatch stopwatch;

    StompMessenger(@Lazy SimpMessageSendingOperations stomp, Stopwatch stopwatch) {
        this.stomp = stomp;
        this.stopwatch = stopwatch;
    }

    @Override
    public void send(Listener to, Object message) {
        send(stomp, to.device(), NEWS, message);
        stopwatch.told();
    }

    @Override
    public void tellWhoIsHere(Listener to, List<Person> people) {
        send(to, PeopleMessage.of(people));
    }

    @Override
    public void tellThatTheyAreOut(Listener to) {
        send(to, new OutMessage());
    }

    @Override
    public void tellToLookAgain(Listener to) {
        WithTransaction.afterCommit(() -> send(to, new AgainMessage()));
    }

    @Override
    public void tellThatItCloses(Listener to, Instant at, boolean comesBack) {
        send(to, new ClosingMessage(at, comesBack));
    }

    /**
     * To a device and not to a person, because the same person can have another one in another campaign. For Spring a
     * device without a name is a user too, and its name is the identifier of the connection.
     */
    static void send(SimpMessageSendingOperations stomp, String device, String queue, Object message) {
        var headers = SimpMessageHeaderAccessor.create();
        headers.setSessionId(device);
        headers.setLeaveMutable(true);
        stomp.convertAndSendToUser(device, queue, message, headers.getMessageHeaders());
    }
}
