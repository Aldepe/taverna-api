package io.github.aldepe.taverna.catalogue;

import io.github.aldepe.taverna.catalogue.Catalogue.Card;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Armor;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.github.aldepe.taverna.rulebook.HeroOption;
import io.github.aldepe.taverna.rulebook.SpellDeed;
import io.github.aldepe.taverna.rulebook.Weapon;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a character is made of, what they know and what they carry. The DM is the one of their campaign, and only what a
 * player can see there comes out.
 */
public interface HeroCatalogue {

    /** One of the things that a character is made of. */
    record Part(EntryId id, String name, HeroOption option) {}

    /** A spell, with what is needed to cast it. */
    record SpellCard(
            EntryId id,
            String name,
            int level,
            List<CharacterClass> classes,
            boolean ritual,
            boolean concentration,
            String castingTime,
            String range,
            Optional<SpellDeed> deed) {

        public SpellCard {
            classes = List.copyOf(classes);
        }
    }

    /** Something to carry. The weight is in kilos. Some of the magic ones only work for whoever attunes to them. */
    record ThingCard(
            EntryId id,
            String name,
            double weight,
            Optional<Weapon> weapon,
            Optional<Armor> armor,
            boolean attunement) {}

    /** An animal that somebody can turn into, or that can go with them. */
    record Beast(
            Card card,
            double size,
            String challenge,
            int hitPoints,
            int armorClass,
            int initiative,
            String speed,
            Map<Ability, Integer> scores,
            Map<Ability, Integer> saves) {

        public Beast {
            scores = Map.copyOf(scores);
            saves = Map.copyOf(saves);
        }
    }

    /** The ones that are still there, in any order. */
    List<Part> parts(Collection<EntryId> which, AccountId dm);

    List<SpellCard> spells(Collection<EntryId> which, AccountId dm);

    List<ThingCard> things(Collection<EntryId> which, AccountId dm);

    /** Only of the ones that come from a book. The players do not find out about the ones that their DM has written. */
    Optional<Beast> beast(EntryId which);

    List<Beast> beasts(List<String> words, double mostChallenge, AccountId dm);
}
