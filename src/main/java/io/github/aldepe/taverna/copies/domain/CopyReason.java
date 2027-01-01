package io.github.aldepe.taverna.copies.domain;

/** Why a copy was made. */
public enum CopyReason {
    /** Somebody asked for it. */
    HAND,
    /** Everybody had just gone. */
    EVENING,
    /** Nobody had made one that day. */
    DAY,
    /** In the middle of a long evening. */
    LONG,
    UPDATE,
    /** When Taverna was closed. */
    STOP,
    /** Before going back to another one. */
    RESTORE
}
