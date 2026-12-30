package io.github.aldepe.taverna.catalogue.domain;

/** Everything that is known about an entry of the catalogue. Each kind has its own. */
public sealed interface Sheet permits Monster, Spell, Equipment, MagicItem, Rule, HeroSheet {

    EntryKind kind();

    /** What it can be looked for by, besides its name. */
    Facets facets();
}
