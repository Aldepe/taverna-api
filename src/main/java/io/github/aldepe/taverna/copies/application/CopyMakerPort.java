package io.github.aldepe.taverna.copies.application;

import io.github.aldepe.taverna.copies.domain.CopyReason;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.function.Function;

/** Makes the copies. It can take from some seconds to some minutes, and it does not come back until it has finished. */
public interface CopyMakerPort {

    /**
     * @param quick without trying the copy, because somebody is playing
     * @return what went wrong on the way to the other place, or nothing
     */
    String make(CopyReason reason, boolean quick) throws CopyFailedException;

    /** Takes to the other place what is not there yet. */
    void sendAway() throws CopyFailedException;

    /** Everything that is in a copy, open somewhere else while somebody looks into it. */
    record OpenCopy(Connection database, Path images) {}

    /** It is closed again when the work ends, well or not. */
    <T> T open(String copy, Function<OpenCopy, T> work) throws CopyFailedException;

    /** Whoever makes them has said why it was not possible. */
    class CopyFailedException extends Exception {

        private static final long serialVersionUID = 1L;

        public CopyFailedException(String why) {
            super(why);
        }

        public CopyFailedException(String why, Throwable cause) {
            super(why, cause);
        }
    }
}
