package io.github.aldepe.taverna.status;

/** What whoever looks after Taverna has to know about, because it does not get better by itself. */
public enum Trouble {
    /** Something has failed, and they have not looked at it yet. */
    FAILURES,
    /** There are things that are in no copy, and there should be one already. */
    NO_COPY,
    LITTLE_DISK,
    /** It should be open to the Internet, and nobody can come in from there. */
    NOT_FROM_OUTSIDE
}
