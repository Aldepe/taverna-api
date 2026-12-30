package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import java.util.List;

/**
 * What nobody has written in the open books about one of their classes or species: its drawing, and what suits it. The
 * ones that cast spells also say from which list.
 */
record Unwritten(
        EmblemView emblem,
        String likes,
        String complexity,
        List<Ability> primary,
        List<Integer> scores,
        CharacterClass list,
        Ability ability,
        List<Integer> prepared,
        Book book) {

    record Book(int first, int eachLevel) {}
}
