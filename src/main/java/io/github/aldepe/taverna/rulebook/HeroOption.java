package io.github.aldepe.taverna.rulebook;

import java.util.List;

/** Each of the things that a character is made of. */
public sealed interface HeroOption permits HeroClass, Subclass, Species, Background, Feat {

    List<Trait> traits();
}
