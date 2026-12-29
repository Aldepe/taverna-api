package io.github.aldepe.taverna.live.infrastructure.stomp;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.stereotype.Component;

/**
 * How many messages a device can send. Carrying a token sends about twenty each second, so whoever goes far beyond that
 * is not playing, and loses the connection.
 */
@Component
class Pace implements ChannelInterceptor {

    static final int MOST_IN_A_SECOND = 150;

    private final Map<String, Second> seconds = new ConcurrentHashMap<>();
    private final Devices devices;
    private final Clock clock;

    Pace(Devices devices, Clock clock) {
        this.devices = devices;
        this.clock = clock;
    }

    private record Second(long number, int messages) {}

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var device = SimpMessageHeaderAccessor.getSessionId(message.getHeaders());
        if (device == null) {
            return message;
        }
        if (SimpMessageHeaderAccessor.getMessageType(message.getHeaders()) == SimpMessageType.DISCONNECT) {
            seconds.remove(device);
            return message;
        }
        var now = clock.instant().getEpochSecond();
        var second = seconds.merge(
                device,
                new Second(now, 1),
                (last, first) -> last.number() == now ? new Second(now, last.messages() + 1) : first);
        if (second.messages() <= MOST_IN_A_SECOND) {
            return message;
        }
        devices.throwOut(device);
        // Nobody else gets to see it.
        return null;
    }
}
