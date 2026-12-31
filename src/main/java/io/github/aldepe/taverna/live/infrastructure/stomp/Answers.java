package io.github.aldepe.taverna.live.infrastructure.stomp;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.live.Done;
import io.github.aldepe.taverna.platform.FailureBook;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.Message;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;

/**
 * Each command gets one answer, whichever module it is for, so that the web knows whether what it is already showing is
 * true. The ones without a command-id do not wait for any.
 */
@ControllerAdvice
class Answers {

    private static final Logger LOG = LoggerFactory.getLogger(Answers.class);

    private static final String ANSWERS = "/queue/answers";
    static final String ANSWERS_OF_EACH = "/user" + ANSWERS;
    private static final String COMMAND = "command-id";
    private static final int LONGEST_ID = 64;
    private static final Pattern IDENTIFIER = Pattern.compile("[0-9a-f]{8}-[0-9a-f-]{27}");

    private final SimpMessageSendingOperations stomp;
    private final FailureBook failures;

    Answers(@Lazy SimpMessageSendingOperations stomp, FailureBook failures) {
        this.stomp = stomp;
        this.failures = failures;
    }

    boolean isFor(Class<?> type) {
        return type == Done.class;
    }

    void done(Message<?> command) {
        answer(command, true, null, null);
    }

    @MessageExceptionHandler
    void refused(RefusedException refusal, Message<?> command) {
        answer(command, false, refusal.reason().toString(), null);
    }

    @MessageExceptionHandler
    void notUnderstood(MessageConversionException error, Message<?> command) {
        LOG.debug("A command that makes no sense", error);
        answer(command, false, null, null);
    }

    @MessageExceptionHandler
    void notValid(MethodArgumentNotValidException error, Message<?> command) {
        LOG.debug("A command that is not complete", error);
        answer(command, false, null, null);
    }

    /** As with the requests, the person gets a code and nothing else. */
    @MessageExceptionHandler
    void failed(Exception error, Message<?> command) {
        var who = SimpMessageHeaderAccessor.getUser(command.getHeaders()) instanceof Authentication signedIn
                        && signedIn.getPrincipal() instanceof SignedInAccount account
                ? Optional.of(account.id())
                : Optional.<AccountId>empty();
        answer(command, false, null, failures.write("LIVE " + whatWasAsked(command), error, who));
    }

    /** Without the identifiers that it has in the middle. */
    private static String whatWasAsked(Message<?> command) {
        var destination = SimpMessageHeaderAccessor.getDestination(command.getHeaders());
        return destination == null ? "?" : IDENTIFIER.matcher(destination).replaceAll("{id}");
    }

    private void answer(Message<?> command, boolean done, String reason, String code) {
        var headers = SimpMessageHeaderAccessor.wrap(command);
        var id = headers.getFirstNativeHeader(COMMAND);
        if (id != null && id.length() <= LONGEST_ID) {
            StompMessenger.send(stomp, headers.getSessionId(), ANSWERS, new AnswerMessage(id, done, reason, code));
        }
    }
}
