package io.github.aldepe.taverna.catalogue.application;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.catalogue.Catalogue;
import io.github.aldepe.taverna.catalogue.HeroCatalogue;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Equipment;
import io.github.aldepe.taverna.catalogue.domain.HeroSheet;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Monster.Section;
import io.github.aldepe.taverna.catalogue.domain.MonsterType;
import io.github.aldepe.taverna.catalogue.domain.Origin.Own;
import io.github.aldepe.taverna.catalogue.domain.Question;
import io.github.aldepe.taverna.catalogue.domain.Reader;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.Score;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.catalogue.domain.WrittenAttack;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Beast;
import io.github.aldepe.taverna.rulebook.Part;
import io.github.aldepe.taverna.rulebook.SpellCard;
import io.github.aldepe.taverna.rulebook.ThingCard;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

/** What the other modules can get from the catalogue. */
@UseCase
public class LendEntries implements Catalogue, HeroCatalogue {

    private final Shelves shelves;
    private final EntryRepositoryPort entries;

    LendEntries(Shelves shelves, EntryRepositoryPort entries) {
        this.shelves = shelves;
        this.entries = entries;
    }

    @Override
    public Card card(EntryId id, AccountId dm) {
        return cardOf(shelves.find(id, new Reader(dm, true)));
    }

    @Override
    public Fighter fighter(EntryId id, AccountId dm) {
        var entry = shelves.find(id, new Reader(dm, true));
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
                monster.sightInTheDark(),
                worth.challenge().text(),
                worth.experience(),
                worth.experienceInLair().orElse(worth.experience()),
                each(monster, score -> Ability.modifier(score.score())),
                each(monster, Score::save),
                monster.skills(),
                monster.powers(false),
                monster.powers(true));
    }

    private static Map<Ability, Integer> each(Monster monster, ToIntFunction<Score> what) {
        return monster.abilities().entrySet().stream()
                .collect(toMap(Map.Entry::getKey, it -> what.applyAsInt(it.getValue())));
    }

    private static Card cardOf(Entry entry) {
        return new Card(
                entry.id(),
                Kind.valueOf(entry.kind().name()),
                entry.name(),
                entry.sheet() instanceof Monster monster ? Optional.of(monster.emblem()) : Optional.<Emblem>empty(),
                entry.origin() instanceof Own own ? own.face() : Optional.<ImageId>empty());
    }

    @Override
    public Lent lend(Collection<EntryId> which, AccountId dm) {
        // Whoever plays with a character is a player, whoever they are.
        var player = new Reader(dm, false);
        var parts = new ArrayList<Part>();
        var spells = new ArrayList<SpellCard>();
        var things = new ArrayList<ThingCard>();
        entries.find(which).stream().filter(entry -> entry.visibleTo(player)).forEach(entry -> {
            switch (entry.sheet()) {
                case HeroSheet(var option) -> parts.add(new Part(entry.id(), entry.name(), option));
                case Spell spell -> spells.add(cardOf(entry, spell));
                case Equipment thing ->
                    things.add(new ThingCard(
                            entry.id(), entry.name(), thing.kilos(), thing.weapon(), thing.armor(), false));
                case MagicItem item ->
                    things.add(new ThingCard(
                            entry.id(),
                            entry.name(),
                            0,
                            Optional.empty(),
                            Optional.empty(),
                            !item.attunement().isEmpty()));
                case Monster monster -> throw new IllegalStateException("A player does not see " + entry.name());
                case Rule rule -> {
                    // Nobody carries it.
                }
            }
        });
        return new Lent(parts, spells, things);
    }

    private static SpellCard cardOf(Entry entry, Spell spell) {
        return new SpellCard(
                entry.id(),
                entry.name(),
                spell.level(),
                spell.classes(),
                spell.ritual(),
                spell.concentration(),
                spell.castingTime(),
                spell.range(),
                spell.deed());
    }

    @Override
    public Optional<Beast> beast(EntryId which) {
        return entries.find(which).stream().flatMap(LendEntries::beastOf).findFirst();
    }

    @Override
    public List<Beast> beasts(List<String> words, double mostChallenge, AccountId dm) {
        var question = new Question(
                words,
                Set.of(EntryKind.MONSTER),
                Set.of(MonsterType.BEAST.name()),
                Optional.empty(),
                Optional.of(mostChallenge),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                false,
                Question.MOST);
        return entries.look(new Reader(dm, true), question).stream()
                .flatMap(LendEntries::beastOf)
                .toList();
    }

    private static Stream<Beast> beastOf(Entry entry) {
        if (entry.origin() instanceof Own
                || !(entry.sheet() instanceof Monster monster)
                || monster.type() != MonsterType.BEAST) {
            return Stream.empty();
        }
        var numbers = monster.numbers();
        return Stream.of(new Beast(
                entry.id(),
                entry.name(),
                monster.emblem(),
                monster.sizes().getFirst().squares(),
                monster.worth().challenge().text(),
                numbers.hitPoints(),
                numbers.armorClass(),
                numbers.initiative(),
                numbers.speed(),
                each(monster, Score::score),
                each(monster, Score::save),
                monster.skills(),
                monster.features().getOrDefault(Section.ACTIONS, List.of()).stream()
                        .flatMap(action -> WrittenAttack.in(action).stream())
                        .toList()));
    }
}
