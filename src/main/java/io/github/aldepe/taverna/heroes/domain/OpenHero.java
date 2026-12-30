package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.List;
import java.util.Optional;

/** A sheet with all its numbers worked out, whose it is and who goes with them. */
public record OpenHero(Hero hero, Reckoning reckoning, Optional<AccountId> owner, List<Companion> companions) {

    public OpenHero {
        companions = List.copyOf(companions);
    }

    public boolean obeys(Viewer viewer) {
        return viewer.dm() || owner.filter(viewer.account()::equals).isPresent();
    }

    /** The others only know their class and their level. The rest is between whoever plays with it and the DM. */
    public SeenHero seenBy(Viewer viewer) {
        return new SeenHero(
                hero.id(),
                reckoning.level(),
                reckoning.classes(),
                Optional.of(this).filter(it -> it.obeys(viewer)));
    }
}
