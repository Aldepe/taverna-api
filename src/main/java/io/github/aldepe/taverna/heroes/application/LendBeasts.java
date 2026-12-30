package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.catalogue.EntryLoan;
import io.github.aldepe.taverna.catalogue.EntryUse;
import io.github.aldepe.taverna.catalogue.HeroCatalogue;
import io.github.aldepe.taverna.heroes.domain.Companion;
import io.github.aldepe.taverna.heroes.domain.Hero;
import io.github.aldepe.taverna.heroes.domain.Play.Form;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.Figures;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import java.util.stream.Collectors;

/** What the catalogue has to know about the characters: which animals each player can read, and what is in use. */
@UseCase
public class LendBeasts implements EntryLoan, EntryUse {

    private final Figures figures;
    private final HeroRepositoryPort heroes;
    private final HeroCatalogue catalogue;

    LendBeasts(Figures figures, HeroRepositoryPort heroes, HeroCatalogue catalogue) {
        this.figures = figures;
        this.heroes = heroes;
        this.catalogue = catalogue;
    }

    /**
     * The ones that their characters know how to turn into, and the ones that go with them. Anybody can write anything in
     * their own sheet, so the first ones have to be animals of the books, and the others have been brought by somebody who
     * could do it.
     */
    @Override
    public boolean isLent(CampaignId campaign, AccountId player, EntryId entry) {
        var theirs = figures.in(campaign).stream()
                .filter(it -> it.owner().filter(player::equals).isPresent())
                .map(Figure::id)
                .collect(Collectors.toSet());
        return !theirs.isEmpty()
                && (heroes.in(campaign).stream()
                                        .filter(hero -> theirs.contains(hero.id()))
                                        .anyMatch(hero -> knows(hero, entry))
                                && catalogue.beast(entry).isPresent()
                        || heroes.companionsIn(campaign).stream().anyMatch(it -> goesWith(it, theirs, entry)));
    }

    private static boolean goesWith(Companion companion, java.util.Set<CreatureId> theirs, EntryId entry) {
        return theirs.contains(companion.hero()) && companion.entry().equals(entry);
    }

    private static boolean knows(Hero hero, EntryId entry) {
        return hero.play().form().map(Form::beast).filter(entry::equals).isPresent()
                || hero.build().picks().values().stream().anyMatch(picked -> picked.contains(entry.toString()));
    }

    @Override
    public boolean isUsing(EntryId entry) {
        return heroes.areUsing(entry);
    }
}
