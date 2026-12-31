package io.github.aldepe.taverna.platform;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.util.DisconnectedClientHelper;

/** Turns errors into answers the web can explain. The details stay in the log. */
@RestControllerAdvice
class ApiErrorHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiErrorHandler.class);

    private final FailureBook failures;

    ApiErrorHandler(FailureBook failures) {
        this.failures = failures;
    }

    @ExceptionHandler
    ProblemDetail refused(RefusedException refusal) {
        if (refusal.getCause() != null) {
            LOG.warn("Refused: {}", refusal.reason(), refusal.getCause());
        }
        var problem = ProblemDetail.forStatusAndDetail(statusOf(refusal.reason()), refusal.getMessage());
        problem.setProperty("reason", refusal.reason());
        return problem;
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> tooManyAttempts(TooManyAttemptsException error) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(AttemptLimiter.WINDOW.toSeconds()))
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, error.getMessage()));
    }

    /** It was cut on the way, or no browser has written it. It is nothing that Taverna has done wrong. */
    @ExceptionHandler
    ProblemDetail uploadWithoutAnEnd(MultipartException error) {
        LOG.warn("An upload could not be read", error);
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The upload has not arrived whole.");
    }

    @ExceptionHandler({CannotCreateTransactionException.class, DataAccessResourceFailureException.class})
    ProblemDetail databaseIsDown(Exception error) {
        LOG.error("The database is not responding", error);
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "The database is not responding.");
    }

    /** The person gets a code, and whoever looks after Taverna finds the rest with it. */
    @ExceptionHandler
    ProblemDetail nobodyExpectedThis(Exception error, HttpServletRequest request) throws Exception {
        if (error instanceof AccessDeniedException || error instanceof AuthenticationException) {
            // They are for Spring Security, which is outside.
            throw error;
        }
        if (DisconnectedClientHelper.isClientDisconnectedException(error)) {
            LOG.debug("Whoever was asking has gone", error);
            return null;
        }
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Something has failed.");
        problem.setProperty("code", failures.write(whatWasAsked(request), error, whoAsks(request)));
        return problem;
    }

    /** Without the identifiers of the address, and never with what is in the body. */
    private static String whatWasAsked(HttpServletRequest request) {
        var pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        return request.getMethod() + " " + (pattern == null ? "?" : pattern);
    }

    private static Optional<AccountId> whoAsks(HttpServletRequest request) {
        return Optional.ofNullable(request.getUserPrincipal())
                .map(Principal::getName)
                .map(UUID::fromString)
                .map(AccountId::new);
    }

    private static HttpStatus statusOf(Reason reason) {
        return switch (reason.kind()) {
            case NOT_SIGNED_IN -> HttpStatus.UNAUTHORIZED;
            case NOT_ALLOWED -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case NO_LONGER_VALID -> HttpStatus.GONE;
            case NOT_ACCEPTABLE -> HttpStatus.UNPROCESSABLE_CONTENT;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
    }
}
