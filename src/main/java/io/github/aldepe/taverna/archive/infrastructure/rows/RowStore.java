package io.github.aldepe.taverna.archive.infrastructure.rows;

import io.github.aldepe.taverna.archive.infrastructure.rows.Tables.OnDelete;
import io.github.aldepe.taverna.archive.infrastructure.rows.Tables.Way;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Takes rows out of a database with everything that hangs from them, and puts them in it. The names of the tables and of
 * the columns always come from the database itself, never from what somebody has sent.
 */
final class RowStore {

    /** The rows of each table, by their primary key. */
    static final class Rows {

        private final Map<String, Map<List<String>, ObjectNode>> all = new LinkedHashMap<>();

        boolean add(String table, List<String> key, ObjectNode row) {
            return all.computeIfAbsent(table, name -> new LinkedHashMap<>()).putIfAbsent(key, row) == null;
        }

        Set<String> tables() {
            return all.keySet();
        }

        Collection<ObjectNode> of(String table) {
            return all.getOrDefault(table, Map.of()).values();
        }

        Set<List<String>> keysOf(String table) {
            return all.getOrDefault(table, Map.of()).keySet();
        }

        boolean has(String table, List<String> key) {
            return all.getOrDefault(table, Map.of()).containsKey(key);
        }

        void remove(String table, List<String> key) {
            all.getOrDefault(table, Map.of()).remove(key);
        }

        int size() {
            return all.values().stream().mapToInt(Map::size).sum();
        }
    }

    private final JdbcClient database;
    private final JsonMapper mapper;
    private final Tables tables;

    RowStore(JdbcClient database, JsonMapper mapper) {
        this.database = database;
        this.mapper = mapper;
        this.tables = Tables.read(database);
    }

    Tables tables() {
        return tables;
    }

    /** The row with this identifier and all the ones that the database would delete with it. */
    void collect(Rows into, String table, Collection<String> ids, Set<String> without) {
        var pending = new ArrayDeque<Map.Entry<String, List<ObjectNode>>>();
        pending.add(Map.entry(
                table,
                addNew(
                        into,
                        table,
                        find(table, List.of("id"), ids.stream().map(List::of).toList()))));
        while (!pending.isEmpty()) {
            var next = pending.poll();
            if (next.getValue().isEmpty()) {
                continue;
            }
            for (var way : tables.waysTo(next.getKey())) {
                if (way.onDelete() == OnDelete.GOES_TOO && !without.contains(way.from())) {
                    var targets = valuesOf(next.getValue(), way.toColumns());
                    pending.add(
                            Map.entry(way.from(), addNew(into, way.from(), find(way.from(), way.columns(), targets))));
                }
            }
        }
    }

    private List<ObjectNode> addNew(Rows into, String table, List<ObjectNode> found) {
        return found.stream()
                .filter(row -> into.add(table, keyOf(table, row), row))
                .toList();
    }

    List<String> keyOf(String table, JsonNode row) {
        return valueOf(row, tables.table(table).key());
    }

    /** The values of some columns, or nothing when any of them is empty. */
    static List<String> valueOf(JsonNode row, List<String> columns) {
        var values = new ArrayList<String>();
        for (var column : columns) {
            var value = row.get(column);
            if (value == null || value.isNull()) {
                return List.of();
            }
            values.add(value.asString());
        }
        return values;
    }

    private static List<List<String>> valuesOf(Collection<ObjectNode> rows, List<String> columns) {
        return rows.stream()
                .map(row -> valueOf(row, columns))
                .filter(value -> !value.isEmpty())
                .distinct()
                .toList();
    }

    /** The rows whose columns have any of these values. */
    List<ObjectNode> find(String table, List<String> columns, List<List<String>> values) {
        if (values.isEmpty()) {
            return List.of();
        }
        var question = database.sql("select (to_jsonb(t) - cast(:left as text[]))::text from \"%s\" t where exists (%s)"
                .formatted(table, among(table, columns)));
        for (var i = 0; i < columns.size(); i++) {
            question = question.param("v" + i, columnOf(values, i));
        }
        return question
                .param("left", tables.table(table).leftOut().toArray(String[]::new))
                .query(String.class)
                .list()
                .stream()
                .map(this::read)
                .toList();
    }

    /** Which of these keys are in the table now. */
    Set<List<String>> existing(String table, Collection<List<String>> keys) {
        return existing(table, tables.table(table).key(), keys);
    }

    Set<List<String>> existing(String table, List<String> columns, Collection<List<String>> values) {
        if (values.isEmpty()) {
            return Set.of();
        }
        var list = List.copyOf(values);
        var asked = columns.stream().map(it -> "t.\"" + it + "\"::text").collect(Collectors.joining(", "));
        var question = database.sql(
                "select %s from \"%s\" t where exists (%s)".formatted(asked, table, among(table, columns)));
        for (var i = 0; i < columns.size(); i++) {
            question = question.param("v" + i, columnOf(list, i));
        }
        return new HashSet<>(question.query((row, number) -> {
                    var key = new ArrayList<String>();
                    for (var i = 1; i <= columns.size(); i++) {
                        key.add(row.getString(i));
                    }
                    return List.copyOf(key);
                })
                .list());
    }

    private static String[] columnOf(List<List<String>> values, int i) {
        return values.stream().map(value -> value.get(i)).toArray(String[]::new);
    }

    /** All the values go in one array for each column, so that it is only one question however many there are. */
    private String among(String table, List<String> columns) {
        var types = columns.stream()
                .map(it -> tables.table(table).column(it).type())
                .toList();
        var arrays = IntStream.range(0, columns.size())
                .mapToObj(i -> "cast(:v%d as %s[])".formatted(i, types.get(i)))
                .collect(Collectors.joining(", "));
        var names = IntStream.range(0, columns.size()).mapToObj(i -> "c" + i).collect(Collectors.joining(", "));
        var same = IntStream.range(0, columns.size())
                .mapToObj(i -> "t.\"%s\" = k.c%d".formatted(columns.get(i), i))
                .collect(Collectors.joining(" and "));
        return "select from unnest(%s) as k (%s) where %s".formatted(arrays, names, same);
    }

    /** The rows that point to some others and would forget them, with the column that says so. */
    List<Map.Entry<Way, ObjectNode>> whatForgets(String table, Collection<ObjectNode> rows, Set<String> without) {
        var found = new ArrayList<Map.Entry<Way, ObjectNode>>();
        for (var way : tables.waysTo(table)) {
            if (way.onDelete() == OnDelete.FORGETS_IT && !without.contains(way.from())) {
                find(way.from(), way.columns(), valuesOf(rows, way.toColumns()))
                        .forEach(row -> found.add(Map.entry(way, row)));
            }
        }
        return found;
    }

    /**
     * Takes away what points to something that is not there. If a row cannot be without it, the row goes too, and then
     * the ones that needed that one.
     */
    void prune(Rows rows, Beyond beyond) {
        var changed = true;
        while (changed) {
            changed = false;
            for (var table : List.copyOf(rows.tables())) {
                for (var way : tables.table(table).ways()) {
                    changed |= prune(rows, tables.table(table), way, beyond);
                }
            }
        }
    }

    /** What there is outside of the rows that are being brought. */
    @FunctionalInterface
    interface Beyond {
        Set<List<String>> existing(Way way, Set<List<String>> values);
    }

    private boolean prune(Rows rows, Tables.Table table, Way way, Beyond beyond) {
        var inside = rows.of(way.to()).stream()
                .map(row -> valueOf(row, way.toColumns()))
                .collect(Collectors.toSet());
        var missing = rows.of(table.name()).stream()
                .map(row -> valueOf(row, way.columns()))
                .filter(value -> !value.isEmpty() && !inside.contains(value))
                .collect(Collectors.toSet());
        if (missing.isEmpty()) {
            return false;
        }
        missing.removeAll(beyond.existing(way, Set.copyOf(missing)));
        if (missing.isEmpty()) {
            return false;
        }
        for (var row : List.copyOf(rows.of(table.name()))) {
            if (missing.contains(valueOf(row, way.columns()))) {
                if (table.needs(way)) {
                    rows.remove(table.name(), keyOf(table.name(), row));
                } else {
                    way.columns().stream()
                            .filter(column -> !table.column(column).needed())
                            .forEach(row::putNull);
                }
            }
        }
        return true;
    }

    /** Each table in one go, so that a row can also point to another one of its own table. */
    void insert(Rows rows) {
        for (var table : tables.inOrder(rows.tables())) {
            if (rows.of(table).isEmpty()) {
                continue;
            }
            // What came with a later version is not in the rows of before, and then it has its usual value.
            var known = rows.of(table).iterator().next();
            var columns = tables.table(table).written().stream()
                    .filter(known::has)
                    .map("\"%s\""::formatted)
                    .collect(Collectors.joining(", "));
            database.sql(("insert into \"%1$s\" (%2$s) select %2$s"
                                    + " from jsonb_populate_recordset(null::\"%1$s\", cast(:rows as jsonb))")
                            .formatted(table, columns))
                    .param(
                            "rows",
                            rows.of(table).stream().map(JsonNode::toString).collect(Collectors.joining(",", "[", "]")))
                    .update();
        }
    }

    ObjectNode read(String row) {
        return (ObjectNode) mapper.readTree(row);
    }
}
