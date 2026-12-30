package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.rulebook.Rest;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * What a character has spent, and what has happened to them since the last rest. Everything says how much is gone, and not
 * how much is left, so going up a level does not need to touch it.
 */
public record Play(
        Map<String, Integer> used,
        Map<Integer, Integer> slots,
        int pactSlots,
        Map<Integer, Integer> hitDice,
        DeathSaves deathSaves,
        boolean inspired,
        Optional<Concentration> concentration,
        Optional<Form> form) {

    public static final Play BEGINNING =
            new Play(Map.of(), Map.of(), 0, Map.of(), DeathSaves.NONE, false, Optional.empty(), Optional.empty());

    /** What anybody can do once in each turn. It is spent as everything else, and comes back when their next one begins. */
    public static final Set<String> PARTS_OF_A_TURN = Set.of("turn/action", "turn/bonus-action", "turn/reaction");

    private static final int MOST = 9999;
    private static final int MOST_KEYS = 200;
    private static final int LONGEST_KEY = 200;

    /** The animal that they have turned into, and how they looked before that. */
    public record Form(EntryId beast, Optional<ImageId> image, Optional<Emblem> emblem, double size) {

        public Form {
            Objects.requireNonNull(beast, "beast");
            Objects.requireNonNull(image, "image");
            Objects.requireNonNull(emblem, "emblem");
        }
    }

    /** The spell that they are thinking about. The name is there in case it is not in the catalogue. */
    public record Concentration(Optional<EntryId> spell, String name) {

        public Concentration {
            Objects.requireNonNull(spell, "spell");
            Objects.requireNonNull(name, "name");
        }
    }

    public Play {
        Objects.requireNonNull(deathSaves, "deathSaves");
        Objects.requireNonNull(concentration, "concentration");
        Objects.requireNonNull(form, "form");
        used = onlySome(used);
        slots = onlySome(slots);
        hitDice = onlySome(hitDice);
        var isWrong = pactSlots < 0
                || pactSlots > MOST
                || used.size() + slots.size() + hitDice.size() > MOST_KEYS
                || used.keySet().stream().anyMatch(key -> key.length() > LONGEST_KEY);
        if (isWrong) {
            throw new RefusedException(HeroProblem.HERO_NOT_VALID);
        }
    }

    private static <K extends Comparable<K>> Map<K, Integer> onlySome(Map<K, Integer> spent) {
        var some = new TreeMap<K, Integer>();
        spent.forEach((key, times) -> {
            if (times < 0 || times > MOST) {
                throw new RefusedException(HeroProblem.HERO_NOT_VALID);
            }
            if (times > 0) {
                some.put(key, times);
            }
        });
        return Map.copyOf(some);
    }

    public int usedOf(String key) {
        return used.getOrDefault(key, 0);
    }

    public int slotsUsedOf(int level) {
        return slots.getOrDefault(level, 0);
    }

    public int hitDiceUsedOf(int sides) {
        return hitDice.getOrDefault(sides, 0);
    }

    public Play using(String key, int times) {
        return new Play(with(used, key, times), slots, pactSlots, hitDice, deathSaves, inspired, concentration, form);
    }

    public Play usingSlots(int level, int times) {
        return new Play(used, with(slots, level, times), pactSlots, hitDice, deathSaves, inspired, concentration, form);
    }

    public Play usingPactSlots(int times) {
        return new Play(used, slots, times, hitDice, deathSaves, inspired, concentration, form);
    }

    public Play usingHitDice(int sides, int times) {
        return new Play(used, slots, pactSlots, with(hitDice, sides, times), deathSaves, inspired, concentration, form);
    }

    private static <K extends Comparable<K>> Map<K, Integer> with(Map<K, Integer> spent, K key, int times) {
        var changed = new TreeMap<>(spent);
        changed.put(key, times);
        return changed;
    }

    public Play dying(DeathSaves newSaves) {
        return new Play(used, slots, pactSlots, hitDice, newSaves, inspired, concentration, form);
    }

    public Play inspired(boolean isInspired) {
        return new Play(used, slots, pactSlots, hitDice, deathSaves, isInspired, concentration, form);
    }

    public Play concentratingOn(Optional<Concentration> something) {
        return new Play(used, slots, pactSlots, hitDice, deathSaves, inspired, something, form);
    }

    public Play lookingLike(Optional<Form> newForm) {
        return new Play(used, slots, pactSlots, hitDice, deathSaves, inspired, concentration, newForm);
    }

    public Play beginningTheirTurn() {
        var left = new TreeMap<>(used);
        left.keySet().removeAll(PARTS_OF_A_TURN);
        return new Play(left, slots, pactSlots, hitDice, deathSaves, inspired, concentration, form);
    }

    /** With a short one, some things come back, and of others only a few. With a long one, all of them. */
    public Play rested(Rest rest, Reckoning sheet) {
        if (rest == Rest.LONG) {
            return new Play(
                    Map.of(),
                    Map.of(),
                    0,
                    Map.of(),
                    DeathSaves.NONE,
                    inspired || sheet.body().inspiredByRest(),
                    Optional.empty(),
                    Optional.empty());
        }
        var left = new TreeMap<>(beginningTheirTurn().used());
        for (var resource : sheet.resources()) {
            left.computeIfPresent(resource.key(), (key, times) -> switch (resource.comeback()) {
                case SHORT -> 0;
                case LONG -> Math.max(0, times - resource.shortly());
            });
        }
        return new Play(left, slots, 0, hitDice, deathSaves, inspired, concentration, form);
    }
}
