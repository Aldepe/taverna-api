package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Objects;

/** What somebody can begin with: some things and some gold. */
public record Kit(int gold, List<Thing> things) {

    /** The name is only for one in particular, such as the arrows among the ammunition. */
    public record Thing(EntryId thing, int count, String name) {
        public Thing {
            Objects.requireNonNull(thing, "thing");
            Objects.requireNonNull(name, "name");
        }
    }

    public Kit {
        things = List.copyOf(things);
    }
}
