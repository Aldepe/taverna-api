package io.github.aldepe.taverna.live.infrastructure.stomp;

import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.messaging.StompSubProtocolErrorHandler;

/** For the messages that are not even STOMP. Without this, Spring answers with what it has inside. */
class QuietErrors extends StompSubProtocolErrorHandler {

    @Override
    public Message<byte[]> handleClientMessageProcessingError(Message<byte[]> message, Throwable error) {
        var headers = StompHeaderAccessor.create(StompCommand.ERROR);
        headers.setMessage("Not understood");
        headers.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
    }
}
