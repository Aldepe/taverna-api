package io.github.aldepe.taverna.shared;

/** A rule does not allow what somebody asked for. It is part of normal life, so it does not collect a stack trace. */
public class RefusedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Reason reason;

    public RefusedException(Reason reason) {
        this(reason, null);
    }

    public RefusedException(Reason reason, Throwable cause) {
        super(reason.explanation(), cause, false, false);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
