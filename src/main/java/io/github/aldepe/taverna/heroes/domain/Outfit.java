package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.heroes.domain.Reckoned.Share;
import io.github.aldepe.taverna.heroes.domain.Reckoned.ShareOf;
import io.github.aldepe.taverna.rulebook.Armor;
import io.github.aldepe.taverna.rulebook.Armor.ArmorKind;
import java.util.List;
import java.util.Optional;

/** What somebody has on. If there are two armours, only the last one counts. */
record Outfit(Optional<Worn> armor, Optional<Worn> shield) {

    /** Without the strength that it needs, it slows down whoever wears it. */
    private static final double BURDEN = -3;

    record Worn(String name, Armor card, int bonus) {}

    static Outfit of(List<Belonging> things, Rulebook book) {
        var worn = things.stream()
                .filter(Belonging::inUse)
                .flatMap(
                        thing -> armorOf(thing, book).stream().map(card -> new Worn(thing.name(), card, thing.bonus())))
                .toList();
        return new Outfit(
                worn.stream().filter(it -> !it.card().isShield()).reduce((before, last) -> last),
                worn.stream().filter(it -> it.card().isShield()).reduce((before, last) -> last));
    }

    private static Optional<Armor> armorOf(Belonging thing, Rulebook book) {
        return thing.armor().or(() -> thing.kind().map(book.things()::get).flatMap(card -> card.armor()));
    }

    boolean isHeavy() {
        return armor.filter(it -> it.card().kind() == ArmorKind.HEAVY).isPresent();
    }

    boolean isNoisy() {
        return armor.filter(it -> it.card().noisy()).isPresent();
    }

    Optional<Share> shieldShare() {
        return shield.map(it -> new Share(ShareOf.THING, it.name(), it.card().base() + it.bonus()));
    }

    Optional<Share> burden(int strength) {
        return armor.filter(it -> it.card().strength() > strength)
                .map(it -> new Share(ShareOf.THING, it.name(), BURDEN));
    }
}
