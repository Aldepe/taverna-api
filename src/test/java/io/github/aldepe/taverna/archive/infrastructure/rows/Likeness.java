package io.github.aldepe.taverna.archive.infrastructure.rows;

import io.github.aldepe.taverna.archive.infrastructure.rows.RowStore.Rows;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * What a campaign has, without what each thing is called inside. Two campaigns with the same likeness have the same in the
 * same places, although no identifier of one is in the other.
 */
final class Likeness {

    private static final Pattern IDENTIFIER =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private Likeness() {}

    static Map<String, List<String>> of(Rows rows) {
        // Each thing is called by what its row says.
        var names = new HashMap<String, String>();
        for (var table : rows.tables()) {
            for (var row : rows.of(table)) {
                if (!row.value("id").isEmpty()) {
                    names.put(
                            row.value("id"),
                            table
                                    + IDENTIFIER
                                            .matcher(row.toString())
                                            .replaceAll("#")
                                            .hashCode());
                }
            }
        }
        var all = new TreeMap<String, List<String>>();
        for (var table : rows.tables()) {
            all.put(
                    table,
                    rows.of(table).stream()
                            .map(row -> IDENTIFIER
                                    .matcher(row.toString())
                                    .replaceAll(found -> names.getOrDefault(found.group(), found.group())))
                            .sorted()
                            .toList());
        }
        return all;
    }
}
