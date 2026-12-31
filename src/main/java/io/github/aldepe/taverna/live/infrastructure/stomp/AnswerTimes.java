package io.github.aldepe.taverna.live.infrastructure.stomp;

import io.github.aldepe.taverna.platform.Stopwatch;
import java.time.Duration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.annotation.support.SimpAnnotationMethodMessageHandler;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ExecutorChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/** How long a command takes since it arrives, with what it waits for its turn. */
@Component
class AnswerTimes implements ExecutorChannelInterceptor {

    private static final String ARRIVED = AnswerTimes.class.getName();

    private final Stopwatch stopwatch;

    AnswerTimes(Stopwatch stopwatch) {
        this.stopwatch = stopwatch;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var headers = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (headers != null && headers.isMutable() && headers.getMessageType() == SimpMessageType.MESSAGE) {
            headers.setHeader(ARRIVED, System.nanoTime());
        }
        return message;
    }

    /** Several listen to the same channel, and only one of them does what the commands say. */
    @Override
    public void afterMessageHandled(
            Message<?> message, MessageChannel channel, MessageHandler handler, Exception failure) {
        if (handler instanceof SimpAnnotationMethodMessageHandler
                && message.getHeaders().get(ARRIVED) instanceof Long arrived) {
            stopwatch.answered(Duration.ofNanos(System.nanoTime() - arrived));
        }
    }
}
