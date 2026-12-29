package io.github.aldepe.taverna.platform;

/** Somebody has to wait before trying again. */
public class TooManyAttemptsException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    TooManyAttemptsException() {
        super("Too many attempts. Try again in a few minutes.", null, false, false);
    }
}
