package io.github.aldepe.taverna.dice.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.Helper;
import java.util.List;

/** The colours of the dice of each person. Until they choose, everybody has some, and not all of them the same. */
@Helper
final class Wardrobe {

    private static final List<Enamel> FIRST =
            List.of(Enamel.RED, Enamel.BLUE, Enamel.GREEN, Enamel.PURPLE, Enamel.TEAL, Enamel.WINE, Enamel.BLACK);

    private final DiceSetRepositoryPort sets;

    Wardrobe(DiceSetRepositoryPort sets) {
        this.sets = sets;
    }

    Enamel enamelOf(AccountId account) {
        return sets.of(account).orElseGet(() -> FIRST.get(Math.floorMod(account.hashCode(), FIRST.size())));
    }
}
