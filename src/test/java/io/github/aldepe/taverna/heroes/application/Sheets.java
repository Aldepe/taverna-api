package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.catalogue.application.Library;
import io.github.aldepe.taverna.heroes.domain.Build;
import io.github.aldepe.taverna.heroes.domain.Play;
import io.github.aldepe.taverna.heroes.domain.Reckoning;
import io.github.aldepe.taverna.shared.AccountId;

/** Works out sheets with the whole catalogue, and without starting the server. */
public final class Sheets {

    private static final Rulebooks RULEBOOKS = new Rulebooks(Library.forTheSheets());

    private Sheets() {}

    public static Reckoning reckon(Build build) {
        return reckon(build, Play.BEGINNING, 20, 0);
    }

    public static Reckoning reckon(Build build, Play play, int granted, int exhaustion) {
        return RULEBOOKS.reckon(build, play, granted, exhaustion, AccountId.random());
    }
}
