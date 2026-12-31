package io.github.aldepe.taverna.archive.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

/**
 * Some rows that belong together, as they are in the database. Each one is a JSON object in a text, because nobody has to
 * understand what is in it: only where it goes.
 *
 * @param rows the ones of each table
 * @param links what other rows said about these ones, and stopped saying when they went away
 */
public record Parcel(Map<String, List<String>> rows, List<Link> links) {

    /**
     * A row that stays, and one of its columns.
     *
     * @param key its primary key, as a JSON object
     * @param before what was in the column
     * @param after what is there now. If it is another thing later, somebody has already decided
     */
    public record Link(String table, String key, String column, String before, String after) {}

    public Parcel {
        var copy = new LinkedHashMap<String, List<String>>();
        rows.forEach((table, some) -> copy.put(table, List.copyOf(some)));
        rows = Collections.unmodifiableMap(copy);
        links = List.copyOf(links);
    }

    public List<String> of(String table) {
        return rows.getOrDefault(table, List.of());
    }

    public int count(String table) {
        return of(table).size();
    }

    public int size() {
        return rows.values().stream().mapToInt(List::size).sum();
    }

    /** One by one, with the table where it goes. */
    public void forEach(BiConsumer<String, String> what) {
        rows.forEach((table, some) -> some.forEach(row -> what.accept(table, row)));
    }

    /** With the rows of another one behind the ones that it has. */
    public Parcel and(Parcel other) {
        var both = new LinkedHashMap<String, List<String>>(rows);
        other.rows.forEach((table, some) -> both.merge(table, some, (mine, theirs) -> {
            var all = new ArrayList<>(mine);
            all.addAll(theirs);
            return all;
        }));
        return new Parcel(
                both, Stream.concat(links.stream(), other.links.stream()).toList());
    }
}
