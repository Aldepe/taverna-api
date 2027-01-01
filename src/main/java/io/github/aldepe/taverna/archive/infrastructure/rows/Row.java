package io.github.aldepe.taverna.archive.infrastructure.rows;

import java.util.List;

/**
 * A row as it is in the database, in JSON. There can be hundreds of thousands of them at once, so they stay as a text, and
 * only what tells one from another, or points to something, is at hand.
 */
final class Row {

    private final String text;
    private final List<String> pointing;
    private final String[] values;

    /**
     * @param pointing the columns that are at hand, which are the same ones for all the rows of a table
     * @param values what they have, or null when they are empty
     */
    Row(String text, List<String> pointing, String[] values) {
        this.text = text;
        this.pointing = pointing;
        this.values = values.clone();
    }

    /** What is in one of those columns, or nothing when it is empty or this table does not have it. */
    String value(String column) {
        var at = pointing.indexOf(column);
        return at < 0 || values[at] == null ? "" : values[at];
    }

    /** What is in some of them, or nothing at all when any of them is empty. */
    List<String> values(List<String> columns) {
        if (columns.size() == 1) {
            var only = value(columns.getFirst());
            return only.isEmpty() ? List.of() : List.of(only);
        }
        var all = columns.stream().map(this::value).toList();
        return all.contains("") ? List.of() : all;
    }

    /** The whole row, as JSON. */
    @Override
    public String toString() {
        return text;
    }
}
