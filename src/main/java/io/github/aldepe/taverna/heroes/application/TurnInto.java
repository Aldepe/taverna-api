package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.catalogue.Catalogue;
import io.github.aldepe.taverna.catalogue.Catalogue.Fighter;
import io.github.aldepe.taverna.catalogue.HeroCatalogue;
import io.github.aldepe.taverna.heroes.domain.HeroProblem;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Shapeshifting;
import io.github.aldepe.taverna.rulebook.Beast;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.Figures;
import io.github.aldepe.taverna.tabletop.Figures.Companion;
import java.util.List;
import java.util.Optional;

/**
 * The animals of a character: the ones that they turn into and the ones that go with them. A player only finds the ones
 * that there are in the books, and nothing else of the bestiary. The DM can give them anything as a companion.
 */
@UseCase
public class TurnInto {

    static final int MOST_COMPANIONS = 12;

    private final HeroDesk desk;
    private final Figures figures;
    private final HeroRepositoryPort heroes;
    private final HeroCatalogue catalogue;
    private final Catalogue bestiary;
    private final HeroNotes notes;

    TurnInto(
            HeroDesk desk,
            Figures figures,
            HeroRepositoryPort heroes,
            HeroCatalogue catalogue,
            Catalogue bestiary,
            HeroNotes notes) {
        this.desk = desk;
        this.figures = figures;
        this.heroes = heroes;
        this.catalogue = catalogue;
        this.bestiary = bestiary;
        this.notes = notes;
    }

    public List<Beast> look(CampaignId campaign, AccountId who, List<String> words, double mostChallenge) {
        desk.member(campaign, who);
        return catalogue.beasts(words, mostChallenge, notes.dmOf(campaign));
    }

    /** It costs one of the times that they can do it, and gives them some points that are lost before the others. */
    public void execute(CampaignId campaign, AccountId who, CreatureId id, EntryId beastId) {
        var turn = desk.turnOf(campaign, who);
        var before = turn.open(id);
        var beast = catalogue.beast(beastId).orElseThrow(() -> new RefusedException(HeroProblem.BEAST_NOT_FOUND));
        var own = Forms.lookWithoutIt(before.figure().look(), before.hero().play());
        var play = before.hero().play().lookingLike(Optional.of(Forms.remembering(own, beast)));
        var gift = before.sheet().shapeshifting();
        var resource = gift.map(Shapeshifting::resource).flatMap(before.sheet()::resource);
        if (resource.isPresent()) {
            var key = resource.get().key();
            play = play.using(key, Math.min(resource.get().most(), play.usedOf(key) + 1));
        }
        turn.save(
                before,
                before.hero().playing(play),
                Forms.lookOf(own, beast),
                before.figure().owner());
        gift.ifPresent(it -> figures.protect(campaign, who, id, it.temporary()));
    }

    public void comeBack(CampaignId campaign, AccountId who, CreatureId id) {
        var turn = desk.turnOf(campaign, who);
        var before = turn.open(id);
        var play = before.hero().play();
        if (play.form().isPresent()) {
            turn.save(
                    before,
                    before.hero().playing(play.lookingLike(Optional.empty())),
                    Forms.lookWithoutIt(before.figure().look(), play),
                    before.figure().owner());
        }
    }

    /** They get a figure of their own next to the character, and the same player moves both. */
    public void bring(
            CampaignId campaign, AccountId who, CreatureId id, CreatureId companion, EntryId entry, String name) {
        var turn = desk.turnOf(campaign, who);
        var hero = turn.open(id);
        if (!turn.viewer().dm() && catalogue.beast(entry).isEmpty()) {
            throw new RefusedException(HeroProblem.BEAST_NOT_FOUND);
        }
        var already = heroes.companionsIn(campaign).stream()
                .filter(it -> it.hero().equals(id))
                .toList();
        if (already.stream().anyMatch(it -> it.id().equals(companion))) {
            return;
        }
        if (already.size() >= MOST_COMPANIONS) {
            throw new RefusedException(HeroProblem.TOO_MANY_HEROES);
        }
        if (figures.find(campaign, companion).isPresent()) {
            throw new RefusedException(HeroProblem.ALREADY_IN_USE);
        }
        var fighter = bestiary.fighter(entry, notes.dmOf(campaign));
        figures.bring(campaign, who, id, companion, toCompanion(fighter, name));
        heroes.add(new io.github.aldepe.taverna.heroes.domain.Companion(companion, id, entry));
        notes.tell(Optional.empty(), hero.moment());
    }

    private static Companion toCompanion(Fighter fighter, String name) {
        return new Companion(
                name.isBlank() ? fighter.card().name() : name,
                fighter.card().emblem().orElseThrow(),
                fighter.size(),
                fighter.hitPoints(),
                fighter.armorClass(),
                fighter.initiative(),
                fighter.speed(),
                fighter.darkvision(),
                fighter.card().id(),
                fighter.powers());
    }

    public void sendAway(CampaignId campaign, AccountId who, CreatureId id, CreatureId companion) {
        var turn = desk.turnOf(campaign, who);
        turn.open(id);
        heroes.companionsIn(campaign).stream()
                .filter(it -> it.id().equals(companion) && it.hero().equals(id))
                .findFirst()
                .ifPresent(it -> figures.remove(campaign, who, companion));
    }
}
