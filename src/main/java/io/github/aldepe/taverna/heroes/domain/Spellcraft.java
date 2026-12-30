package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.heroes.domain.Adjustment.Figure;
import io.github.aldepe.taverna.heroes.domain.Gathering.How;
import io.github.aldepe.taverna.heroes.domain.Gathering.Known;
import io.github.aldepe.taverna.heroes.domain.Reckoned.Share;
import io.github.aldepe.taverna.heroes.domain.Reckoned.ShareOf;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Caster;
import io.github.aldepe.taverna.heroes.domain.Reckoning.KnownSpell;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Magic;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Pact;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Readiness;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Resource;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Casting;
import io.github.aldepe.taverna.rulebook.Casting.Kind;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.Change.Target;
import io.github.aldepe.taverna.rulebook.Free;
import io.github.aldepe.taverna.rulebook.SpellCard;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/** The spells of a character, and everything else that they can only do a few times. */
final class Spellcraft {

    private static final int EASIEST = 8;

    /** The table for those who learn from several classes at once. Each number is of a level of spell. */
    private static final List<List<Integer>> SLOTS = List.of(
            List.of(2),
            List.of(3),
            List.of(4, 2),
            List.of(4, 3),
            List.of(4, 3, 2),
            List.of(4, 3, 3),
            List.of(4, 3, 3, 1),
            List.of(4, 3, 3, 2),
            List.of(4, 3, 3, 3, 1),
            List.of(4, 3, 3, 3, 2),
            List.of(4, 3, 3, 3, 2, 1),
            List.of(4, 3, 3, 3, 2, 1),
            List.of(4, 3, 3, 3, 2, 1, 1),
            List.of(4, 3, 3, 3, 2, 1, 1),
            List.of(4, 3, 3, 3, 2, 1, 1, 1),
            List.of(4, 3, 3, 3, 2, 1, 1, 1),
            List.of(4, 3, 3, 3, 2, 1, 1, 1, 1),
            List.of(4, 3, 3, 3, 3, 1, 1, 1, 1),
            List.of(4, 3, 3, 3, 3, 2, 1, 1, 1),
            List.of(4, 3, 3, 3, 3, 2, 2, 1, 1));

    private final Reckoner reckoner;
    private final Gathering all;
    private final Map<String, Resource> resources = new LinkedHashMap<>();
    private final Magic magic;

    Spellcraft(Reckoner reckoner) {
        this.reckoner = reckoner;
        this.all = reckoner.all();
        reckoner.changes(Change.Uses.class)
                .forEach(live -> add(toResource(live.change(), reckoner.scaleOf(live.source()))));
        var spells = spells();
        this.magic = new Magic(casters(), slots(), pact(), spells);
    }

    Magic magic() {
        return magic;
    }

    List<Resource> resources() {
        return List.copyOf(resources.values());
    }

    private static Resource toResource(Change.Uses uses, io.github.aldepe.taverna.rulebook.Scale scale) {
        return new Resource(
                uses.name(),
                uses.name(),
                uses.amount().wholeIn(scale),
                uses.comeback(),
                uses.shortly(),
                uses.pool(),
                uses.roll().map(roll -> Arms.rolled(roll, scale)),
                Optional.empty());
    }

    /** The same thing from two places is not twice as much. The last one counts, unless it gives less. */
    private void add(Resource resource) {
        if (resource.most() > 0) {
            resources.merge(resource.key(), resource, (before, last) -> last.most() >= before.most() ? last : before);
        }
    }

    // ---- The slots

    private Stream<Gathering.Caster> castersWithout(Kind kind) {
        return all.casters.stream()
                .filter(it -> it.casting().kind() != kind)
                .filter(it -> it.casting().bestSpellAt(it.source().level()) > 0);
    }

    private List<Integer> slots() {
        var casters = castersWithout(Kind.PACT).toList();
        if (casters.size() == 1) {
            var only = casters.getFirst();
            return only.casting().slotsAt(only.source().level());
        }
        var level = casters.stream()
                .mapToInt(it -> worthOf(it.casting().kind(), it.source().level()))
                .sum();
        return level == 0 ? List.of() : SLOTS.get(Math.min(level, SLOTS.size()) - 1);
    }

    /** How much each class counts when there are several. */
    private static int worthOf(Kind kind, int level) {
        return switch (kind) {
            case FULL -> level;
            case HALF -> Math.ceilDiv(level, 2);
            case THIRD -> level / 3;
            case PACT -> 0;
        };
    }

    private Optional<Pact> pact() {
        return all.casters.stream()
                .filter(it -> it.casting().kind() == Kind.PACT)
                .map(it -> it.casting().slotsAt(it.source().level()))
                .filter(slots -> !slots.isEmpty())
                .map(slots -> new Pact(slots.size(), slots.getLast()))
                .findFirst();
    }

    // ---- The spells

    private List<Caster> casters() {
        return all.casters.stream()
                .map(it -> new Caster(
                        it.source().key(),
                        it.source().name(),
                        it.casting().ability(),
                        difficulty(it.casting().ability()),
                        attack(it.casting().ability()),
                        bestOf(it.casting(), it.source().level())))
                .toList();
    }

    private static int bestOf(Casting casting, int level) {
        return casting.bestSpellAt(level);
    }

    private Reckoned difficulty(Ability ability) {
        var shares = Stream.concat(
                        Stream.of(
                                Reckoner.share(ShareOf.BASE, "", EASIEST),
                                reckoner.abilityShare(ability),
                                reckoner.proficiencyShare(1)),
                        reckoner.bonusesTo(Target.SPELL_DIFFICULTY, ""))
                .toList();
        return reckoner.adjusted(Figure.SPELL_DIFFICULTY, "", shares);
    }

    private Reckoned attack(Ability ability) {
        var shares = Stream.concat(
                        Stream.of(
                                reckoner.abilityShare(ability),
                                reckoner.proficiencyShare(1),
                                reckoner.exhaustionShare()),
                        reckoner.bonusesTo(Target.SPELL_ATTACK, ""))
                .toList();
        return reckoner.adjusted(Figure.SPELL_ATTACK, "", shares);
    }

    /** By their level and by their name. The ones that are always prepared do not have to be in the others too. */
    private List<KnownSpell> spells() {
        var some = new ArrayList<Known>();
        reckoner.changes(Change.Grants.class)
                .map(live -> new Known(
                        live.source(), live.change().spell(), live.change().free(), How.ALWAYS))
                .forEach(some::add);
        some.addAll(all.known);
        var prepared = new HashSet<String>();
        some.stream().filter(it -> it.how() == How.PREPARED).forEach(it -> prepared.add(keyOf(it)));
        var seen = new HashSet<String>();
        return some.stream()
                .filter(it -> it.how() != How.BOOK || !prepared.contains(keyOf(it)))
                .filter(it -> seen.add(keyOf(it)))
                .map(this::toSpell)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt((KnownSpell it) -> it.card().level())
                        .thenComparing(it -> it.card().name(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static String keyOf(Known known) {
        return known.spell() + "@" + known.source().family();
    }

    private KnownSpell toSpell(Known known) {
        var card = reckoner.book().spells().get(known.spell());
        if (card == null) {
            return null;
        }
        var source = known.source();
        var ability = abilityOf(source);
        return new KnownSpell(
                keyOf(known),
                card,
                source.name(),
                readinessOf(known, card),
                ability,
                attack(ability).whole(),
                difficulty(ability).whole(),
                reckoner.modifier(ability),
                card.isCantrip() ? bonusOf(source) : 0,
                known.free().filter(free -> !free.isAtWill()).map(free -> freeOf(known, card, free)),
                known.free().filter(Free::isAtWill).isPresent());
    }

    private static Readiness readinessOf(Known known, SpellCard card) {
        if (card.isCantrip()) {
            return Readiness.CANTRIP;
        }
        return switch (known.how()) {
            case CANTRIP, ALWAYS -> Readiness.ALWAYS;
            case PREPARED -> Readiness.PREPARED;
            case BOOK -> Readiness.BOOK;
        };
    }

    /** The key of what pays for it instead of a slot. */
    private String freeOf(Known known, SpellCard card, Free free) {
        var key = card.id() + "@" + known.source().key();
        add(new Resource(
                key,
                card.name(),
                free.amount().orElseThrow().wholeIn(reckoner.scaleOf(known.source())),
                free.comeback(),
                0,
                false,
                Optional.empty(),
                Optional.of(card.id())));
        return key;
    }

    /** The one of the class, or the one that they have chosen, or the best that they have. */
    private Ability abilityOf(Source source) {
        return Optional.ofNullable(all.castingAbilities.get(source.key()))
                .or(() -> source.heroClass().flatMap(it -> it.casting().map(Casting::ability)))
                .orElseGet(() -> Stream.of(Ability.INTELLIGENCE, Ability.WISDOM, Ability.CHARISMA)
                        .max(Comparator.comparingInt(reckoner::modifier))
                        .orElseThrow());
    }

    /** What a feature of a class adds to the damage of the cantrips of the same class. */
    private int bonusOf(Source source) {
        return (int) reckoner.changes(Change.Bonus.class)
                .filter(live -> live.change().target() == Target.CANTRIP_DAMAGE)
                .filter(live -> live.source().family().equals(source.family()))
                .map(live -> new Share(
                        ShareOf.TRAIT, live.trait(), live.change().amount().in(reckoner.scaleOf(live.source()))))
                .mapToDouble(Share::amount)
                .sum();
    }
}
