package io.github.aldepe.taverna.rulebook;

import java.util.List;
import java.util.Objects;

/** Something that a character has or can do from a level, in words and in numbers. The key is unique in what gives it. */
public record Trait(String key, String name, int level, String text, List<Change> changes, List<Choice> choices) {

    public Trait {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(text, "text");
        changes = List.copyOf(changes);
        choices = List.copyOf(choices);
    }
}
