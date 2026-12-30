package io.github.aldepe.taverna.catalogue;

import io.github.aldepe.taverna.rulebook.Beast;
import io.github.aldepe.taverna.rulebook.Part;
import io.github.aldepe.taverna.rulebook.SpellCard;
import io.github.aldepe.taverna.rulebook.ThingCard;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * What a character is made of, what they know and what they carry. The DM is the one of their campaign, and only what a
 * player can see there comes out.
 */
public interface HeroCatalogue {

    /** Whichever of these there were among some identifiers, in any order. */
    record Lent(List<Part> parts, List<SpellCard> spells, List<ThingCard> things) {

        public Lent {
            parts = List.copyOf(parts);
            spells = List.copyOf(spells);
            things = List.copyOf(things);
        }
    }

    /** What is not there any more, or is not for them, does not come. */
    Lent lend(Collection<EntryId> which, AccountId dm);

    /** Only of the ones that come from a book. The players do not find out about the ones that their DM has written. */
    Optional<Beast> beast(EntryId which);

    List<Beast> beasts(List<String> words, double mostChallenge, AccountId dm);
}
