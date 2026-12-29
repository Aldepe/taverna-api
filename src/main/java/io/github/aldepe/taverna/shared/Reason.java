package io.github.aldepe.taverna.shared;

import java.io.Serializable;

/** Why something cannot be done. Each module has its own list, and the web turns each reason into a text. */
public interface Reason extends Serializable {

    enum Kind {
        NOT_SIGNED_IN,
        NOT_ALLOWED,
        NOT_FOUND,
        CONFLICT,
        NO_LONGER_VALID,
        NOT_ACCEPTABLE,
        UNAVAILABLE
    }

    Kind kind();

    /** In plain words, for whoever is using the API. */
    String explanation();
}
