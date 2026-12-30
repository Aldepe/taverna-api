package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.heroes.domain.Play;
import io.github.aldepe.taverna.heroes.domain.Play.Form;
import io.github.aldepe.taverna.rulebook.Beast;
import io.github.aldepe.taverna.tabletop.Figures.Appearance;
import java.util.Optional;

/** How somebody looks when they turn into an animal, and when they come back. */
final class Forms {

    private Forms() {}

    /** The name is still theirs, because everybody knows who it is. */
    static Appearance lookOf(Appearance look, Beast beast) {
        return new Appearance(look.name(), Optional.empty(), Optional.of(beast.emblem()), beast.size());
    }

    static Form remembering(Appearance look, Beast beast) {
        return new Form(beast.id(), look.image(), look.emblem(), look.size());
    }

    static Appearance lookWithoutIt(Appearance look, Play play) {
        return play.form()
                .map(form -> new Appearance(look.name(), form.image(), form.emblem(), form.size()))
                .orElse(look);
    }
}
