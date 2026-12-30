package io.github.aldepe.taverna.heroes.domain;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.heroes.domain.Adjustment.Figure;
import io.github.aldepe.taverna.heroes.domain.Gathering.Live;
import io.github.aldepe.taverna.heroes.domain.Reckoned.Share;
import io.github.aldepe.taverna.heroes.domain.Reckoned.ShareOf;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Body;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Check;
import io.github.aldepe.taverna.heroes.domain.Reckoning.ClassLevels;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Decision;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Feature;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Load;
import io.github.aldepe.taverna.heroes.domain.Reckoning.OptionName;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Score;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Shapeshifting;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Training;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Beast;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.Change.Degree;
import io.github.aldepe.taverna.rulebook.Change.Field;
import io.github.aldepe.taverna.rulebook.Change.Grade;
import io.github.aldepe.taverna.rulebook.Change.On;
import io.github.aldepe.taverna.rulebook.Change.Sense;
import io.github.aldepe.taverna.rulebook.Change.Target;
import io.github.aldepe.taverna.rulebook.Change.Way;
import io.github.aldepe.taverna.rulebook.Choice;
import io.github.aldepe.taverna.rulebook.Choice.Of;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.rulebook.Scale;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.rulebook.Species;
import io.github.aldepe.taverna.shared.EntryId;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

/**
 * Works out the sheet of a character. It does not say anything about what is against the rules: whatever has been chosen
 * counts, and any number can be corrected by hand.
 */
public final class Reckoner {

    private static final int EVERY_CHECK = 2;
    private static final double EVERY_STEP = 1.5;
    private static final int PASSIVE = 10;
    private static final int PASSIVE_EDGE = 5;
    private static final double USUAL_SPEED = 9;
    private static final double KILOS_FOR_EACH_POINT = 7.5;

    /** As the sheets of the monsters say it. */
    private static final Map<Way, String> WAYS =
            Map.of(Way.CLIMB, "trepar", Way.SWIM, "nadar", Way.FLY, "volar", Way.BURROW, "excavar");

    private final Build build;
    private final Rulebook book;
    private final int exhaustion;
    private final int level;
    private final Gathering all;
    private final Reckoned proficiency;
    private final Map<Ability, Reckoned> ownScores;
    private final Map<Ability, Reckoned> scores;

    private Reckoner(Build build, int granted, Rulebook book, int exhaustion) {
        this.build = build;
        this.book = book;
        this.exhaustion = exhaustion;
        this.level = Math.clamp(build.levels().size(), 1, granted);
        this.all = new Gathering(build, book, level);
        this.proficiency = adjusted(Figure.PROFICIENCY, "", List.of(share(ShareOf.BASE, "", 2 + (level - 1) / 4)));
        this.ownScores = reckonScores();
        this.scores = book.beast().map(this::turnedInto).orElse(ownScores);
    }

    /** The levels that the DM has not granted do not count, and neither do the numbers of what is not in the catalogue. */
    public static Reckoning reckon(Build build, int granted, Rulebook book, int exhaustion) {
        return new Reckoner(build, granted, book, exhaustion).everything();
    }

    /** What a rulebook still needs to have the spells that come by themselves with the features. */
    public static Set<EntryId> spellsOf(Build build, int granted, Rulebook book) {
        var level = Math.clamp(build.levels().size(), 1, granted);
        var all = new Gathering(build, book, level);
        var ids = new LinkedHashSet<EntryId>();
        all.known.forEach(known -> ids.add(known.spell()));
        all.changes.stream()
                .map(Live::change)
                .filter(Change.Grants.class::isInstance)
                .forEach(change -> ids.add(((Change.Grants) change).spell()));
        return ids;
    }

    private Reckoning everything() {
        var saves = each(Ability.values(), this::save);
        var skills = each(Skill.values(), this::skill);
        var arms = new Arms(this);
        var magic = new Spellcraft(this);
        return new Reckoning(
                level,
                all.classes.stream().map(this::toLevels).toList(),
                all.species.map(Rulebook.Found::name).orElse(""),
                build.background()
                        .map(book.parts()::get)
                        .map(part -> part.name())
                        .orElse(""),
                all.size,
                proficiency,
                each(Ability.values(), ability -> new Score(scores.get(ability), modifier(ability), check(ability))),
                saves,
                skills,
                body(skills.get(Skill.PERCEPTION)),
                training(),
                arms.fight(),
                magic.resources(),
                magic.magic(),
                features(),
                decisions(),
                load(),
                shapeshifting());
    }

    private static <K extends Enum<K>, V> Map<K, V> each(K[] keys, java.util.function.Function<K, V> how) {
        return Stream.of(keys).collect(toMap(key -> key, how));
    }

    private ClassLevels toLevels(Source source) {
        return new ClassLevels(
                source.entry().orElseThrow(),
                source.name(),
                source.level(),
                source.heroClass().orElseThrow().die(),
                all.subclasses.getOrDefault(source.key(), ""));
    }

    // ---- What the other parts of the calculation need

    Build build() {
        return build;
    }

    Rulebook book() {
        return book;
    }

    Gathering all() {
        return all;
    }

    int proficiency() {
        return proficiency.whole();
    }

    int modifier(Ability ability) {
        return Ability.modifier(scores.get(ability).whole());
    }

    static Share share(ShareOf of, String name, double amount) {
        return new Share(of, name, amount);
    }

    Share abilityShare(Ability ability) {
        return share(ShareOf.ABILITY, ability.name(), modifier(ability));
    }

    Share proficiencyShare(double times) {
        return share(ShareOf.PROFICIENCY, "", Math.floor(proficiency.total() * times));
    }

    /** It is taken away from everything that is rolled with a die of twenty. */
    Share exhaustionShare() {
        return share(ShareOf.EXHAUSTION, "", -exhaustion * EVERY_CHECK);
    }

    Scale scaleOf(Source source) {
        return new Scale() {
            @Override
            public int level() {
                return source.level();
            }

            @Override
            public int proficiency() {
                return proficiency.whole();
            }

            @Override
            public int modifier(Ability ability) {
                return Reckoner.this.modifier(ability);
            }

            @Override
            public String column(String name) {
                return source.heroClass()
                        .map(it -> it.column(name, source.level()))
                        .orElse("");
            }
        };
    }

    /** The changes of a kind, in the order in which they arrive. */
    <T extends Change> Stream<LiveOf<T>> changes(Class<T> kind) {
        return all.changes.stream()
                .filter(live -> kind.isInstance(live.change()))
                .map(live -> new LiveOf<>(live.source(), live.trait(), kind.cast(live.change())));
    }

    record LiveOf<T extends Change>(Source source, String trait, T change) {}

    Stream<Share> bonusesTo(Target target, String of) {
        return changes(Change.Bonus.class)
                .filter(live -> live.change().target() == target
                        && (live.change().which().isEmpty()
                                || live.change().which().contains(of))
                        && isTheCase(live.change().when()))
                .map(live -> share(
                        ShareOf.TRAIT, live.trait(), live.change().amount().in(scaleOf(live.source()))));
    }

    private boolean isTheCase(Change.When when) {
        return switch (when) {
            case ALWAYS -> true;
            case ARMORED -> outfit().armor().isPresent();
            case UNARMORED -> outfit().armor().isEmpty() && outfit().shield().isEmpty();
            case NO_HEAVY_ARMOR -> !outfit().isHeavy();
        };
    }

    Outfit outfit() {
        return Outfit.of(build.things(), book);
    }

    Reckoned adjusted(Figure figure, String of, List<Share> shares) {
        var byHand = build.adjustments().stream()
                .filter(it -> it.isFor(figure, of) || it.isFor(figure, ""))
                .toList();
        var exact = byHand.stream().filter(Adjustment::exact).reduce((before, last) -> last);
        if (exact.isPresent()) {
            return Reckoned.of(List.of(
                    share(ShareOf.BY_HAND, exact.get().why(), exact.get().amount())));
        }
        return Reckoned.of(Stream.concat(
                        shares.stream(), byHand.stream().map(it -> share(ShareOf.BY_HAND, it.why(), it.amount())))
                .toList());
    }

    private Edge edgeOn(On on, String of) {
        return changes(Change.Edge.class)
                        .map(LiveOf::change)
                        .anyMatch(change -> change.on() == on
                                && (change.which().isEmpty() || change.which().contains(of)))
                ? Edge.ADVANTAGE
                : Edge.NONE;
    }

    // ---- The scores

    private Map<Ability, Reckoned> reckonScores() {
        var shares = new EnumMap<Ability, List<Share>>(Ability.class);
        for (var ability : Ability.values()) {
            var base = build.scores().getOrDefault(ability, Build.USUAL_SCORE);
            shares.put(ability, new ArrayList<>(List.of(share(ShareOf.BASE, "", base))));
        }
        for (var live : all.changes) {
            switch (live.change()) {
                case Change.Raise(var from, var ability, var by, var most) -> {
                    var now = Reckoned.of(shares.get(ability)).whole();
                    var more = Math.max(0, Math.min(by, most - now));
                    addTo(shares.get(ability), live, more);
                }
                case Change.AtLeast(var from, var ability, var score) -> {
                    var now = Reckoned.of(shares.get(ability)).whole();
                    addTo(shares.get(ability), live, Math.max(0, score - now));
                }
                default -> {
                    // It does not have anything to do with the scores.
                }
            }
        }
        return each(Ability.values(), ability -> adjusted(Figure.SCORE, ability.name(), shares.get(ability)));
    }

    /** The points that come one by one from the same place are only one share. */
    private static void addTo(List<Share> shares, Live live, double more) {
        var name = live.trait().isEmpty() ? live.source().name() : live.trait();
        var last = shares.getLast();
        if (last.of() == ShareOf.TRAIT && last.name().equals(name)) {
            shares.set(shares.size() - 1, share(ShareOf.TRAIT, name, last.amount() + more));
        } else {
            shares.add(share(ShareOf.TRAIT, name, more));
        }
    }

    /** The body is the one of the animal, and the mind is still theirs. */
    private Map<Ability, Reckoned> turnedInto(Beast beast) {
        return each(Ability.values(), ability -> switch (ability) {
            case STRENGTH, DEXTERITY, CONSTITUTION ->
                Reckoned.of(List.of(
                        share(ShareOf.BEAST, beast.name(), beast.scores().getOrDefault(ability, Build.USUAL_SCORE))));
            case INTELLIGENCE, WISDOM, CHARISMA -> ownScores.get(ability);
        });
    }

    // ---- What is rolled with a die of twenty

    private Optional<Grade> gradeOf(Field field, String name) {
        return changes(Change.Proficiency.class)
                .map(LiveOf::change)
                .filter(change -> change.field() == field
                        && (change.which().isEmpty() || change.which().contains(name)))
                .map(Change.Proficiency::grade)
                .max(Enum::compareTo);
    }

    private static double timesOf(Optional<Grade> grade) {
        return grade.map(it -> switch (it) {
                    case HALF -> 0.5;
                    case PROFICIENT -> 1.0;
                    case EXPERT -> 2.0;
                })
                .orElse(0.0);
    }

    private Check check(Ability ability) {
        return new Check(
                Reckoned.of(List.of(abilityShare(ability), exhaustionShare())),
                Optional.empty(),
                edgeOn(On.ABILITY, ability.name()));
    }

    private Check save(Ability ability) {
        var grade = gradeOf(Field.SAVE, ability.name());
        var shares = Stream.of(
                        Stream.of(abilityShare(ability), proficiencyShare(timesOf(grade))),
                        bonusesTo(Target.SAVE, ability.name()),
                        Stream.of(exhaustionShare()))
                .flatMap(it -> it)
                .toList();
        var bonus = adjusted(Figure.SAVE, ability.name(), shares);
        var better = book.beast().map(beast -> beast.saves().getOrDefault(ability, Integer.MIN_VALUE));
        return new Check(orTheOneOfTheBeast(bonus, better), grade, edgeOn(On.SAVE, ability.name()));
    }

    private Check skill(Skill skill) {
        var grade = gradeOf(Field.SKILL, skill.name());
        var shares = Stream.of(
                        Stream.of(abilityShare(skill.ability()), proficiencyShare(timesOf(grade))),
                        bonusesTo(Target.SKILL, skill.name()),
                        Stream.of(exhaustionShare()))
                .flatMap(it -> it)
                .toList();
        var bonus = adjusted(Figure.SKILL, skill.name(), shares);
        var better = book.beast().map(beast -> beast.skills().getOrDefault(skill, Integer.MIN_VALUE));
        var edge = edgeOn(On.SKILL, skill.name())
                .and(edgeOn(On.ABILITY, skill.ability().name()));
        var isHeard = skill == Skill.STEALTH && book.beast().isEmpty() && outfit().isNoisy();
        return new Check(orTheOneOfTheBeast(bonus, better), grade, isHeard ? edge.and(Edge.DISADVANTAGE) : edge);
    }

    private Reckoned orTheOneOfTheBeast(Reckoned own, Optional<Integer> other) {
        return other.filter(bonus -> bonus > own.total())
                .map(bonus -> Reckoned.of(
                        List.of(share(ShareOf.BEAST, book.beast().orElseThrow().name(), bonus))))
                .orElse(own);
    }

    // ---- The body

    private Body body(Check perception) {
        var initiative = Stream.of(
                        Stream.of(abilityShare(Ability.DEXTERITY)),
                        bonusesTo(Target.INITIATIVE, ""),
                        Stream.of(exhaustionShare()))
                .flatMap(it -> it)
                .toList();
        var speed = speed();
        var moves = moves(speed.total());
        return new Body(
                armorClass(),
                hitPoints(),
                hitDice(),
                new Check(
                        adjusted(Figure.INITIATIVE, "", initiative),
                        Optional.empty(),
                        edgeOn(On.INITIATIVE, "").and(edgeOn(On.ABILITY, Ability.DEXTERITY.name()))),
                speed,
                moves,
                book.beast().map(Beast::speed).orElseGet(() -> inWords(speed.total(), moves)),
                passive(perception),
                senses(),
                defences(),
                edgeOn(On.DEATH, ""),
                changes(Change.Inspires.class).findAny().isPresent());
    }

    private Reckoned passive(Check perception) {
        var edge = perception.edge() == Edge.ADVANTAGE ? PASSIVE_EDGE : 0;
        var shares = new ArrayList<>(List.of(share(ShareOf.BASE, "", PASSIVE + edge)));
        shares.addAll(perception.bonus().shares());
        return adjusted(Figure.PASSIVE_PERCEPTION, "", shares);
    }

    private Reckoned armorClass() {
        var shares = book.beast()
                .map(beast -> List.of(share(ShareOf.BEAST, beast.name(), beast.armorClass())))
                .orElseGet(() -> Stream.concat(protection().stream(), bonusesTo(Target.ARMOR_CLASS, ""))
                        .toList());
        return adjusted(Figure.ARMOR_CLASS, "", shares);
    }

    /** Whatever they have on, or else the best of the ways that they have of doing without it. */
    private List<Share> protection() {
        var outfit = outfit();
        if (outfit.armor().isPresent()) {
            var worn = outfit.armor().get();
            var dexterity = worn.card().dexterityOf(modifier(Ability.DEXTERITY));
            return Stream.concat(
                            Stream.of(
                                    share(
                                            ShareOf.THING,
                                            worn.name(),
                                            worn.card().base() + worn.bonus()),
                                    share(ShareOf.ABILITY, Ability.DEXTERITY.name(), dexterity)),
                            outfit.shieldShare().stream())
                    .toList();
        }
        var withNothing = Stream.concat(
                        Stream.of(share(ShareOf.BASE, "", Build.USUAL_SCORE), abilityShare(Ability.DEXTERITY)),
                        outfit.shieldShare().stream())
                .toList();
        return Stream.concat(
                        Stream.of(withNothing),
                        changes(Change.Unarmored.class)
                                .filter(live -> live.change().shield()
                                        || outfit.shield().isEmpty())
                                .map(live -> unarmored(live.change(), outfit)))
                .max((one, other) -> Double.compare(sum(one), sum(other)))
                .orElse(withNothing);
    }

    private List<Share> unarmored(Change.Unarmored change, Outfit outfit) {
        return Stream.of(
                        Stream.of(share(ShareOf.BASE, "", Build.USUAL_SCORE), abilityShare(Ability.DEXTERITY)),
                        change.abilities().stream().map(this::abilityShare),
                        outfit.shieldShare().stream())
                .flatMap(it -> it)
                .toList();
    }

    private static double sum(List<Share> shares) {
        return shares.stream().mapToDouble(Share::amount).sum();
    }

    /** An animal keeps the points of whoever is inside. */
    private Reckoned hitPoints() {
        var constitution = Ability.modifier(ownScores.get(Ability.CONSTITUTION).whole());
        var shares = new ArrayList<Share>();
        for (var source : all.classes) {
            shares.add(share(ShareOf.CLASS, source.name(), diceOf(source)));
        }
        shares.add(share(ShareOf.ABILITY, Ability.CONSTITUTION.name(), constitution * (double) level));
        bonusesTo(Target.HIT_POINTS, "").forEach(shares::add);
        var points = adjusted(Figure.HIT_POINTS, "", shares);
        return points.total() < 1 ? new Reckoned(1, points.shares()) : points;
    }

    /** All of the first die, and of each of the others what was rolled, or a bit more than the half. */
    private int diceOf(Source source) {
        var die = source.heroClass().orElseThrow().die();
        var own = new ArrayList<Build.ClassLevel>();
        var points = 0;
        for (var i = 0; i < Math.min(level, build.levels().size()); i++) {
            var each = build.levels().get(i);
            if (source.entry().filter(each.heroClass()::equals).isPresent()) {
                own.add(each);
                points += i == 0 ? die : each.die().orElse(die / 2 + 1);
            }
        }
        return own.isEmpty() ? 0 : points;
    }

    private Map<Integer, Integer> hitDice() {
        var dice = new TreeMap<Integer, Integer>();
        all.classes.forEach(source ->
                dice.merge(source.heroClass().map(HeroClass::die).orElseThrow(), source.level(), Integer::sum));
        return dice;
    }

    private Reckoned speed() {
        if (book.beast().isPresent()) {
            var beast = book.beast().get();
            return adjusted(Figure.SPEED, "", List.of(share(ShareOf.BEAST, beast.name(), metresIn(beast.speed()))));
        }
        var base = all.species.map(Rulebook.Found::option).map(Species::speed).orElse(USUAL_SPEED);
        var shares = Stream.of(
                        Stream.of(share(
                                ShareOf.BASE,
                                all.species.map(Rulebook.Found::name).orElse(""),
                                base)),
                        bonusesTo(Target.SPEED, ""),
                        outfit().burden(scores.get(Ability.STRENGTH).whole()).stream(),
                        Stream.of(share(ShareOf.EXHAUSTION, "", -exhaustion * EVERY_STEP)))
                .flatMap(it -> it)
                .toList();
        return adjusted(Figure.SPEED, "", shares);
    }

    /** From "12 m, trepar 12 m". */
    private static double metresIn(String speed) {
        return Stream.of(speed.split(" "))
                .findFirst()
                .filter(first -> first.matches("\\d+(,\\d+)?"))
                .map(first -> Double.parseDouble(first.replace(',', '.')))
                .orElse(0.0);
    }

    private Map<Way, Double> moves(double onFoot) {
        if (book.beast().isPresent()) {
            return Map.of();
        }
        var moves = new EnumMap<Way, Double>(Way.class);
        changes(Change.Moves.class)
                .map(LiveOf::change)
                .forEach(change -> moves.merge(change.way(), change.metres().orElse(onFoot), Math::max));
        return moves;
    }

    private static String inWords(double onFoot, Map<Way, Double> moves) {
        return Stream.concat(
                        Stream.of(metres(onFoot)),
                        moves.entrySet().stream().map(it -> WAYS.get(it.getKey()) + " " + metres(it.getValue())))
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private static String metres(double some) {
        return new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.of("es"))).format(some) + " m";
    }

    private Map<Sense, Double> senses() {
        return furthest(changes(Change.Senses.class).map(LiveOf::change).toList(), Change.Senses::metres);
    }

    private static Map<Sense, Double> furthest(List<Change.Senses> some, ToDoubleFunction<Change.Senses> how) {
        var senses = new EnumMap<Sense, Double>(Sense.class);
        some.forEach(change -> senses.merge(change.sense(), how.applyAsDouble(change), Math::max));
        return senses;
    }

    private Map<Degree, Set<String>> defences() {
        var defences = new EnumMap<Degree, Set<String>>(Degree.class);
        changes(Change.Defence.class)
                .map(LiveOf::change)
                .forEach(change -> defences.computeIfAbsent(change.degree(), degree -> new TreeSet<>())
                        .addAll(change.against()));
        return defences;
    }

    // ---- Everything else

    private Training training() {
        return new Training(
                with(all.weapons, Field.WEAPON),
                with(all.armor, Field.ARMOR),
                with(all.tools, Field.TOOL),
                with(Set.of(), Field.LANGUAGE));
    }

    private Set<String> with(Set<String> first, Field field) {
        var some = new LinkedHashSet<>(first);
        changes(Change.Proficiency.class)
                .map(LiveOf::change)
                .filter(change -> change.field() == field)
                .forEach(change -> some.addAll(change.which()));
        return some;
    }

    private List<Feature> features() {
        return all.gained.stream()
                .map(it -> new Feature(
                        it.source().name(), it.source().kind(), it.source().entry(), it.key(), it.name(), it.level()))
                .toList();
    }

    private List<Decision> decisions() {
        return all.open.stream()
                .map(this::toDecision)
                .filter(decision -> decision.amount() > 0 || !decision.picked().isEmpty())
                .toList();
    }

    private Decision toDecision(Gathering.Open it) {
        var choice = it.choice();
        var scale = scaleOf(it.source());
        return new Decision(
                it.path(),
                it.source().name(),
                it.source().kind(),
                it.source().entry(),
                it.trait(),
                choice.of(),
                choice.amount().wholeIn(scale),
                suggestedFor(it),
                choice.category(),
                choice.spells(),
                choice.upTo().map(most -> most.in(scale)),
                choice.most(),
                choice.options().stream()
                        .map(option -> new OptionName(option.key(), option.name()))
                        .toList(),
                it.picked());
    }

    private List<String> suggestedFor(Gathering.Open it) {
        Choice choice = it.choice();
        if (choice.fromTheClass()) {
            return it.source().heroClass().stream()
                    .flatMap(heroClass -> heroClass.skills().from().stream())
                    .map(Enum::name)
                    .toList();
        }
        if (choice.of() == Of.EXPERTISE && choice.which().isEmpty()) {
            return Stream.of(Skill.values())
                    .map(Enum::name)
                    .filter(name -> gradeOf(Field.SKILL, name)
                            .filter(grade -> grade != Grade.HALF)
                            .isPresent())
                    .toList();
        }
        return choice.which();
    }

    /** Whatever has the choice of the animals also has the uses that it costs. */
    private Optional<Shapeshifting> shapeshifting() {
        return all.open.stream()
                .filter(it -> it.choice().of() == Of.BEAST)
                .findFirst()
                .map(it -> new Shapeshifting(
                        changes(Change.Uses.class)
                                .filter(live -> live.source().equals(it.source())
                                        && live.trait().equals(it.trait()))
                                .map(live -> live.change().name())
                                .findFirst()
                                .orElse(""),
                        it.source().level(),
                        it.choice()
                                .upTo()
                                .map(most -> most.in(scaleOf(it.source())))
                                .orElse(0.0),
                        it.picked().stream()
                                .map(Rulebook::idIn)
                                .flatMap(Optional::stream)
                                .toList()));
    }

    private Load load() {
        var things = build.things().stream()
                .mapToDouble(thing -> thing.count() * kilosOf(thing))
                .sum();
        var times = changes(Change.Carries.class)
                .mapToInt(live -> live.change().times())
                .max();
        return new Load(
                Math.round((things + build.purse().kilos()) * 100) / 100.0,
                scores.get(Ability.STRENGTH).total() * KILOS_FOR_EACH_POINT * times.orElse(1),
                (int) build.things().stream().filter(Belonging::attuned).count());
    }

    private double kilosOf(Belonging thing) {
        return thing.weight()
                .or(() -> thing.kind().map(book.things()::get).map(card -> card.weight()))
                .orElse(0.0);
    }
}
