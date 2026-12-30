package io.github.aldepe.taverna.rulebook;

import java.util.List;
import java.util.Objects;

/** One of the things that somebody can choose, with what it changes. It can ask for something else. */
public record Option(String key, String name, String text, List<Change> changes, List<Choice> choices) {

    public Option {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(text, "text");
        changes = List.copyOf(changes);
        choices = List.copyOf(choices);
    }
}
