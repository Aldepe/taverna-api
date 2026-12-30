package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.Catalogue;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Origin.Own;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Optional;

/** What the other modules can get from the catalogue. */
@UseCase
public class LendEntries implements Catalogue {

    private final EntryRepositoryPort entries;

    LendEntries(EntryRepositoryPort entries) {
        this.entries = entries;
    }

    @Override
    public Card card(EntryId id, AccountId dm) {
        return cardOf(find(id, dm));
    }

    @Override
    public Fighter fighter(EntryId id, AccountId dm) {
        var entry = find(id, dm);
        if (!(entry.sheet() instanceof Monster monster)) {
            throw new RefusedException(CatalogueProblem.ENTRY_NOT_FOUND);
        }
        var numbers = monster.numbers();
        var worth = monster.worth();
        return new Fighter(
                cardOf(entry),
                monster.sizes().getFirst().squares(),
                numbers.hitPoints(),
                numbers.armorClass(),
                numbers.initiative(),
                numbers.speed(),
                worth.challenge().text(),
                worth.experience(),
                worth.experienceInLair().orElse(worth.experience()),
                monster.powers(false),
                monster.powers(true));
    }

    private Entry find(EntryId id, AccountId dm) {
        var viewer = new Viewer(dm, true);
        return entries.find(id)
                .filter(entry -> entry.visibleTo(viewer))
                .orElseThrow(() -> new RefusedException(CatalogueProblem.ENTRY_NOT_FOUND));
    }

    private static Card cardOf(Entry entry) {
        return new Card(
                entry.id(),
                Kind.valueOf(entry.kind().name()),
                entry.name(),
                entry.sheet() instanceof Monster monster ? Optional.of(monster.emblem()) : Optional.<Emblem>empty(),
                entry.origin() instanceof Own own ? own.face() : Optional.<ImageId>empty());
    }
}
