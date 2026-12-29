package io.github.aldepe.taverna.live.infrastructure.stomp;

import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.live.application.MessengerPort;
import io.github.aldepe.taverna.live.infrastructure.stomp.PresenceMessage.OutMessage;
import io.github.aldepe.taverna.live.infrastructure.stomp.PresenceMessage.PeopleMessage;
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

    StompMessenger(@Lazy SimpMessageSendingOperations stomp) {
        this.stomp = stomp;
    }

    @Override
    public void send(Listener to, Object message) {
        send(stomp, to.device(), NEWS, message);
    }

    @Override
    public void tellWhoIsHere(Listener to, List<Person> people) {
        send(to, PeopleMessage.of(people));
    }

    @Override
    public void tellThatTheyAreOut(Listener to) {
        send(to, new OutMessage());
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
