package io.github.aldepe.taverna.archive.infrastructure.rows;

import io.github.aldepe.taverna.archive.application.RowSource;
import io.github.aldepe.taverna.archive.infrastructure.rows.Tables.OnDelete;
import io.github.aldepe.taverna.archive.infrastructure.rows.Tables.Way;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Takes rows out of a database with everything that hangs from them, and puts them in it. The names of the tables and of
 * the columns always come from the database itself, never from what somebody has sent.
 */
final class RowStore {

    /** How many rows come at once from the database, which otherwise gives a whole table. */
    private static final int ROWS_AT_ONCE = 1000;

    /** How long the text is that goes to the database at once, more or less. */
    private static final int TEXT_AT_ONCE = 1024 * 1024;

    /** The rows of each table, by their primary key. */
    static final class Rows {

        private final Map<String, Map<List<String>, Row>> all = new LinkedHashMap<>();

        boolean add(String table, List<String> key, Row row) {
            return all.computeIfAbsent(table, name -> new LinkedHashMap<>()).putIfAbsent(key, row) == null;
        }

        Set<String> tables() {
            return all.keySet();
        }

        Collection<Row> of(String table) {
            return all.getOrDefault(table, Map.of()).values();
        }

        Set<List<String>> keysOf(String table) {
            return all.getOrDefault(table, Map.of()).keySet();
        }

        boolean has(String table, List<String> key) {
            return all.getOrDefault(table, Map.of()).containsKey(key);
        }

        /** The same rows, with something else in some of them. Their keys do not change. */
        void change(String table, UnaryOperator<Row> how) {
            if (all.containsKey(table)) {
                all.get(table).replaceAll((key, row) -> how.apply(row));
            }
        }

        void remove(String table, List<String> key) {
            all.getOrDefault(table, Map.of()).remove(key);
        }

        /** Gives the rows of a table one by one, and forgets each one of them. */
        void empty(String table, Consumer<Row> what) {
            var rows = of(table).iterator();
            while (rows.hasNext()) {
                var row = rows.next();
                rows.remove();
                what.accept(row);
            }
        }
    }

    private final JdbcClient database;
    private final JsonMapper mapper;
    private final Tables tables;
    private final Map<String, List<String>> pointing = new HashMap<>();

    /** Many rows say the same identifiers, and each one is only once in the memory. */
    private final Map<String, String> values = new HashMap<>();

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
        var pending = new ArrayDeque<Map.Entry<String, List<Row>>>();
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

    private List<Row> addNew(Rows into, String table, List<Row> found) {
        return found.stream()
                .filter(row -> into.add(table, keyOf(table, row), row))
                .toList();
    }

    List<String> keyOf(String table, Row row) {
        return row.values(tables.table(table).key());
    }

    private static List<List<String>> valuesOf(Collection<Row> rows, List<String> columns) {
        return rows.stream()
                .map(row -> row.values(columns))
                .filter(value -> !value.isEmpty())
                .distinct()
                .toList();
    }

    /** The rows whose columns have any of these values. */
    List<Row> find(String table, List<String> columns, List<List<String>> values) {
        if (values.isEmpty()) {
            return List.of();
        }
        var question = database.sql("select (to_jsonb(t) - cast(:left as text[]))::text from \"%s\" t where exists (%s)"
                .formatted(table, among(table, columns)));
        for (var i = 0; i < columns.size(); i++) {
            question = question.param("v" + i, columnOf(values, i));
        }
        return question.param("left", tables.table(table).leftOut().toArray(String[]::new))
                .withFetchSize(ROWS_AT_ONCE)
                .query((row, number) -> read(table, row.getString(1)))
                .list();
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
    List<Map.Entry<Way, Row>> whatForgets(String table, Collection<Row> rows, Set<String> without) {
        var found = new ArrayList<Map.Entry<Way, Row>>();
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
                .map(row -> row.values(way.toColumns()))
                .collect(Collectors.toSet());
        var missing = rows.of(table.name()).stream()
                .map(row -> row.values(way.columns()))
                .filter(value -> !value.isEmpty() && !inside.contains(value))
                .collect(Collectors.toSet());
        if (missing.isEmpty()) {
            return false;
        }
        missing.removeAll(beyond.existing(way, Set.copyOf(missing)));
        if (missing.isEmpty()) {
            return false;
        }
        if (table.needs(way)) {
            rows.of(table.name()).removeIf(row -> missing.contains(row.values(way.columns())));
        } else {
            var forgotten = way.columns().stream()
                    .filter(column -> !table.column(column).needed())
                    .toList();
            rows.change(
                    table.name(),
                    row -> missing.contains(row.values(way.columns()))
                            ? with(table.name(), row, open -> forgotten.forEach(open::putNull))
                            : row);
        }
        return true;
    }

    /** Little by little, so that not even the longest table is twice in the memory. */
    void insert(Rows rows) {
        for (var table : tables.inOrder(rows.tables())) {
            if (rows.of(table).isEmpty()) {
                continue;
            }
            // What came with a later version is not in the rows of before, and then it has its usual value.
            var known = open(rows.of(table).iterator().next().toString());
            var columns = tables.table(table).written().stream()
                    .filter(known::has)
                    .map("\"%s\""::formatted)
                    .collect(Collectors.joining(", "));
            var order = ("insert into \"%1$s\" (%2$s) select %2$s"
                            + " from jsonb_populate_recordset(null::\"%1$s\", cast(:rows as jsonb))")
                    .formatted(table, columns);
            // A row can need another one of its own table, and then they have to go together.
            var together =
                    tables.table(table).ways().stream().anyMatch(way -> way.to().equals(table));
            var some = new StringBuilder();
            for (var row : rows.of(table)) {
                if (!together && some.length() > TEXT_AT_ONCE) {
                    insert(order, some);
                    some = new StringBuilder();
                }
                some.append(some.isEmpty() ? "[" : ",").append(row);
            }
            insert(order, some);
        }
    }

    private void insert(String order, StringBuilder rows) {
        database.sql(order).param("rows", rows.append(']').toString()).update();
    }

    Rows rowsOf(RowSource source) {
        var rows = new Rows();
        source.forEach((table, text) -> {
            var row = read(table, text);
            rows.add(table, keyOf(table, row), row);
        });
        return rows;
    }

    /** Looks for what has to be at hand, without understanding the rest. */
    Row read(String table, String text) {
        var columns = pointing.computeIfAbsent(table, name -> tables.table(name).pointing());
        var found = new String[columns.size()];
        try (var parser = mapper.createParser(text)) {
            parser.nextToken();
            while (parser.nextToken() == JsonToken.PROPERTY_NAME) {
                var at = columns.indexOf(parser.currentName());
                var value = parser.nextToken();
                if (at < 0) {
                    parser.skipChildren();
                } else if (value.isScalarValue()) {
                    found[at] = value == JsonToken.VALUE_NULL ? null : onlyOnce(parser.getString());
                } else {
                    throw new IllegalArgumentException(
                            "A row of " + table + " points to something that is not a value");
                }
            }
        }
        return new Row(text, columns, found);
    }

    private String onlyOnce(String value) {
        var before = values.putIfAbsent(value, value);
        return before == null ? value : before;
    }

    /** With everything that is in it. There should never be many at once. */
    ObjectNode open(String row) {
        return (ObjectNode) mapper.readTree(row);
    }

    /** The same row with something else in it. */
    Row with(String table, Row row, Consumer<ObjectNode> change) {
        var open = open(row.toString());
        change.accept(open);
        return read(table, open.toString());
    }
}
