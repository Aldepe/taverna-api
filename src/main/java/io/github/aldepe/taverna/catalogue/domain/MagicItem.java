package io.github.aldepe.taverna.catalogue.domain;

import java.util.Objects;

/**
 * A magic item. It can say which weapons or armours it can be, who can attune to it, and which rarity each of them has
 * when there are several.
 */
public record MagicItem(
        MagicItemCategory category, String only, Rarity rarity, String rarities, String attunement, String text)
        implements Sheet {

    public MagicItem {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(only, "only");
        Objects.requireNonNull(rarity, "rarity");
        Objects.requireNonNull(rarities, "rarities");
        Objects.requireNonNull(attunement, "attunement");
        Objects.requireNonNull(text, "text");
    }

    @Override
    public EntryKind kind() {
        return EntryKind.MAGIC_ITEM;
    }

    @Override
    public Facets facets() {
        return Facets.of(category).withRarity(rarity);
    }
}
