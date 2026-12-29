package io.github.aldepe.taverna.live.infrastructure.stomp;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.stereotype.Component;

/**
 * Whoever tries something that no honest browser would, such as writing in the queue of another person, loses the
 * connection. It has to be the first one to see each message, to hear what the others say about it: Spring keeps the
 * messages of each device in order, and in exchange it only writes the refusals in the log.
 */
@Component
class Doorkeeper implements ChannelInterceptor {

    private final Devices devices;

    Doorkeeper(Devices devices) {
        this.devices = devices;
    }

    @Override
    public void afterSendCompletion(Message<?> message, MessageChannel channel, boolean sent, Exception refusal) {
        if (refusal != null) {
            devices.throwOut(SimpMessageHeaderAccessor.getSessionId(message.getHeaders()));
        }
    }
}
