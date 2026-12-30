package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.catalogue.HeroCatalogue;
import io.github.aldepe.taverna.catalogue.HeroCatalogue.Lent;
import io.github.aldepe.taverna.heroes.domain.Build;
import io.github.aldepe.taverna.heroes.domain.Play;
import io.github.aldepe.taverna.heroes.domain.Play.Form;
import io.github.aldepe.taverna.heroes.domain.Reckoner;
import io.github.aldepe.taverna.heroes.domain.Reckoning;
import io.github.aldepe.taverna.heroes.domain.Rulebook;
import io.github.aldepe.taverna.rulebook.Background;
import io.github.aldepe.taverna.rulebook.Beast;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.Helper;
import java.util.HashSet;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Brings from the catalogue whatever is needed to work out a character. */
@Helper
final class Rulebooks {

    private final HeroCatalogue catalogue;

    Rulebooks(HeroCatalogue catalogue) {
        this.catalogue = catalogue;
    }

    Reckoning reckon(Build build, Play play, int granted, int exhaustion, AccountId dm) {
        return Reckoner.reckon(build, granted, open(build, play, granted, dm), exhaustion);
    }

    /**
     * It goes three times at most: for what the player has chosen, for the feat that comes with the background, and for the
     * spells that come with the features.
     */
    private Rulebook open(Build build, Play play, int granted, AccountId dm) {
        var beast = play.form().map(Form::beast).flatMap(catalogue::beast);
        var mentioned = build.mentioned();
        var chosen = catalogue.lend(mentioned, dm);
        var feats = chosen.parts().stream()
                .map(part -> part.option() instanceof Background it ? it.feat() : Optional.<EntryId>empty())
                .flatMap(Optional::stream)
                .collect(Collectors.toSet());
        var withFeats = feats.isEmpty() ? chosen : both(chosen, catalogue.lend(feats, dm));
        var first = toRulebook(withFeats, beast);
        var spells = new HashSet<>(Reckoner.spellsOf(build, granted, first));
        spells.removeAll(mentioned);
        return spells.isEmpty() ? first : toRulebook(both(withFeats, catalogue.lend(spells, dm)), beast);
    }

    private static Lent both(Lent one, Lent other) {
        return new Lent(
                Stream.concat(one.parts().stream(), other.parts().stream()).toList(),
                Stream.concat(one.spells().stream(), other.spells().stream()).toList(),
                Stream.concat(one.things().stream(), other.things().stream()).toList());
    }

    private static Rulebook toRulebook(Lent lent, Optional<Beast> beast) {
        return Rulebook.of(lent.parts(), lent.spells(), lent.things(), beast);
    }
}
