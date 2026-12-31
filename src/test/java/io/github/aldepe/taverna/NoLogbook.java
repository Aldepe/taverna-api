package io.github.aldepe.taverna;

import io.github.aldepe.taverna.shared.Logbook;

/** For the tests in which nobody is going to read it. */
public final class NoLogbook {

    public static final Logbook NOBODY_WRITES = line -> {};

    private NoLogbook() {}
}
