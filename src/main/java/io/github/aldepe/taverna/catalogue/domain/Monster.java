package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Power;
import io.github.aldepe.taverna.shared.Power.Comeback;
import io.github.aldepe.taverna.shared.Power.PowerKind;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** The whole sheet of a monster, or of anybody who fights like one. */
public record Monster(
        MonsterType type,
        List<MonsterSize> sizes,
        Optional<MonsterSize> swarmOf,
        String tags,
        String alignment,
        Emblem emblem,
        Numbers numbers,
        Map<Ability, Score> abilities,
        Map<Detail, String> details,
        Worth worth,
        Map<Section, List<Feature>> features,
        Optional<LegendaryUses> legendary)
        implements Sheet {

    private static final int MAX_WORDS_LENGTH = 80;
    private static final int MAX_DETAIL_LENGTH = 400;
    private static final int MAX_FEATURES = 60;

    /** In a list of spells: "- **1/día cada uno:** *volar*, *invisibilidad*". */
    private static final Pattern SPELLS_OF_THE_DAY = Pattern.compile(
            "^- \\*\\*(\\d{1,3})/(?:día|day)[^*]*\\*\\*(.*)$", Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);

    private static final Pattern SPELL = Pattern.compile("\\*([^*]+)\\*");

    /** What is a list of words in the sheet. */
    public enum Detail {
        SKILLS,
        VULNERABILITIES,
        RESISTANCES,
        IMMUNITIES,
        GEAR,
        SENSES,
        LANGUAGES
    }

    public enum Section {
        TRAITS,
        ACTIONS,
        BONUS_ACTIONS,
        REACTIONS,
        LEGENDARY_ACTIONS
    }

    /** What the table needs. The speed is a text, because some also fly or swim. */
    public record Numbers(
            int armorClass, int initiative, int hitPoints, String hitDice, String speed, int proficiency) {

        private static final int MOST_ARMOR = 99;
        private static final int BIGGEST_BONUS = 50;
        private static final int MOST_HIT_POINTS = 9999;
        private static final int MAX_SPEED_LENGTH = 120;
        private static final int MOST_PROFICIENCY = 12;
        private static final Pattern DICE = Pattern.compile("\\d{1,3}d\\d{1,3}(?: [+-] \\d{1,4})?");

        public Numbers {
            var isWrong = armorClass < 0
                    || armorClass > MOST_ARMOR
                    || Math.abs(initiative) > BIGGEST_BONUS
                    || hitPoints < 1
                    || hitPoints > MOST_HIT_POINTS
                    || !hitDice.isEmpty() && !DICE.matcher(hitDice).matches()
                    || proficiency < 0
                    || proficiency > MOST_PROFICIENCY;
            if (isWrong) {
                throw new RefusedException(CatalogueProblem.ENTRY_NOT_VALID);
            }
            speed = line(speed, MAX_SPEED_LENGTH);
        }
    }

    /** What the characters win by defeating it. In its lair it is more dangerous. */
    public record Worth(Challenge challenge, int experience, Optional<Integer> experienceInLair) {

        private static final int MOST = 1_000_000;

        public Worth {
            Objects.requireNonNull(challenge, "challenge");
            if (isWrong(experience) || experienceInLair.filter(Worth::isWrong).isPresent()) {
                throw new RefusedException(CatalogueProblem.ENTRY_NOT_VALID);
            }
        }

        private static boolean isWrong(int points) {
            return points < 0 || points > MOST;
        }
    }

    /** How many legendary actions it has between one of its turns and the next. */
    public record LegendaryUses(int times, int timesInLair) {

        private static final int MOST = 10;

        public LegendaryUses {
            if (times < 1 || timesInLair < times || timesInLair > MOST) {
                throw new RefusedException(CatalogueProblem.ENTRY_NOT_VALID);
            }
        }
    }

    public Monster {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(swarmOf, "swarmOf");
        Objects.requireNonNull(emblem, "emblem");
        Objects.requireNonNull(numbers, "numbers");
        Objects.requireNonNull(worth, "worth");
        Objects.requireNonNull(legendary, "legendary");
        sizes = List.copyOf(sizes);
        tags = line(tags, MAX_WORDS_LENGTH);
        alignment = line(alignment, MAX_WORDS_LENGTH);
        abilities = Map.copyOf(abilities);
        details = written(details);
        features = inOrder(features);
        if (sizes.isEmpty()
                || abilities.size() != Ability.values().length
                || features.values().stream().mapToInt(List::size).sum() > MAX_FEATURES) {
            throw new RefusedException(CatalogueProblem.ENTRY_NOT_VALID);
        }
    }

    private static String line(String text, int maxLength) {
        return text.isBlank() ? "" : Texts.name(text, maxLength, CatalogueProblem.ENTRY_NOT_VALID);
    }

    private static Map<Detail, String> written(Map<Detail, String> details) {
        var some = new EnumMap<Detail, String>(Detail.class);
        details.forEach((detail, text) -> {
            if (!text.isBlank()) {
                some.put(detail, line(text, MAX_DETAIL_LENGTH));
            }
        });
        return Map.copyOf(some);
    }

    private static Map<Section, List<Feature>> inOrder(Map<Section, List<Feature>> features) {
        var some = new EnumMap<Section, List<Feature>>(Section.class);
        features.forEach((section, list) -> {
            if (!list.isEmpty()) {
                some.put(section, List.copyOf(list));
            }
        });
        return Map.copyOf(some);
    }

    @Override
    public EntryKind kind() {
        return EntryKind.MONSTER;
    }

    @Override
    public Facets facets() {
        return Facets.of(type).withLevel(worth.challenge().value()).withWords(tags);
    }

    public List<Feature> features(Section section) {
        return features.getOrDefault(section, List.of());
    }

    /** The ones that it is good at, out of the words of its sheet. */
    public Map<Skill, Integer> skills() {
        return WrittenFacts.skills(details.getOrDefault(Detail.SKILLS, ""));
    }

    /** In metres, by itself and without any light. */
    public double sightInTheDark() {
        return WrittenFacts.sightInTheDark(details.getOrDefault(Detail.SENSES, ""));
    }

    /** What has to be counted while it fights, in the order of its sheet. */
    public List<Power> powers(boolean inLair) {
        var powers = new ArrayList<Power>();
        for (var section : Section.values()) {
            for (var feature : features(section)) {
                feature.uses()
                        .map(uses -> new Power(
                                PowerKind.FEATURE, feature.name(), comebackOf(uses), uses.times(inLair), uses.from()))
                        .ifPresent(powers::add);
                powers.addAll(spellsOfTheDay(feature));
            }
        }
        if (!features(Section.REACTIONS).isEmpty()) {
            powers.add(new Power(PowerKind.REACTION, "", Comeback.TURN, 1, Optional.empty()));
        }
        legendary
                .map(uses -> inLair ? uses.timesInLair() : uses.times())
                .map(times -> new Power(PowerKind.LEGENDARY_ACTIONS, "", Comeback.TURN, times, Optional.empty()))
                .ifPresent(powers::add);
        return powers;
    }

    private static Comeback comebackOf(Uses uses) {
        return switch (uses.per()) {
            case DAY -> Comeback.DAY;
            case REST -> Comeback.REST;
            case RECHARGE -> Comeback.RECHARGE;
        };
    }

    private static List<Power> spellsOfTheDay(Feature feature) {
        return SPELLS_OF_THE_DAY
                .matcher(feature.text())
                .results()
                .flatMap(line -> spellsIn(line.group(2)).map(spell -> aFewTimesADay(spell, line)))
                .toList();
    }

    private static Stream<String> spellsIn(String text) {
        return SPELL.matcher(text).results().map(found -> found.group(1));
    }

    private static Power aFewTimesADay(String spell, MatchResult line) {
        return new Power(PowerKind.SPELL, spell, Comeback.DAY, Integer.parseInt(line.group(1)), Optional.empty());
    }
}
