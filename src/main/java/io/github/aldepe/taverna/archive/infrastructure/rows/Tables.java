package io.github.aldepe.taverna.archive.infrastructure.rows;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * What the database says about its own tables: which columns they have and which ones lead to another table. It is asked,
 * and not written here, so that a new table is taken into account without anybody having to remember it.
 */
record Tables(Map<String, Table> byName) {

    /** What happens with a row when the one that it points to is deleted. */
    enum OnDelete {
        GOES_TOO,
        FORGETS_IT,
        DOES_NOT_LET
    }

    /** @param generated the database fills it in by itself, so nobody can write it */
    record Column(String name, String type, boolean needed, boolean generated) {}

    record Table(String name, List<Column> columns, List<String> key, List<Way> ways) {

        Column column(String column) {
            return columns.stream()
                    .filter(it -> it.name().equals(column))
                    .findFirst()
                    .orElseThrow();
        }

        List<String> written() {
            return columns.stream()
                    .filter(it -> !it.generated())
                    .map(Column::name)
                    .toList();
        }

        /** The identifiers of something that does not have to exist any more, because no foreign key says so. */
        List<String> loose() {
            return identifiers().stream()
                    .filter(it -> !key.contains(it)
                            && ways.stream().noneMatch(way -> way.columns().contains(it)))
                    .toList();
        }

        List<String> identifiers() {
            return columns.stream()
                    .filter(it -> it.type().equals("uuid"))
                    .map(Column::name)
                    .toList();
        }

        /** What tells a row from another, and what can point to something. */
        List<String> pointing() {
            return Stream.of(
                            key,
                            ways.stream().flatMap(way -> way.columns().stream()).toList(),
                            loose())
                    .flatMap(List::stream)
                    .distinct()
                    .toList();
        }

        /** What does not have to be read, because nobody can write it again. The key is what tells one row from another. */
        List<String> leftOut() {
            return columns.stream()
                    .filter(Column::generated)
                    .map(Column::name)
                    .filter(it -> !key.contains(it))
                    .toList();
        }

        /** Without all of what it points to, the row cannot be there. */
        boolean needs(Way way) {
            return way.columns().stream().anyMatch(it -> column(it).needed());
        }
    }

    /** A foreign key: the columns of a table that say which row of another one it is about. */
    record Way(String from, List<String> columns, String to, List<String> toColumns, OnDelete onDelete) {}

    private static final String COLUMNS = """
            select c.relname as "table", a.attname as name, format_type(a.atttypid, a.atttypmod) as type,
                   a.attnotnull as needed, a.attgenerated <> '' or a.attidentity <> '' as generated,
                   coalesce(a.attnum = any (k.conkey), false) as key
            from pg_class c
            join pg_attribute a on a.attrelid = c.oid and a.attnum > 0 and not a.attisdropped
            left join pg_constraint k on k.conrelid = c.oid and k.contype = 'p'
            where c.relnamespace = current_schema()::regnamespace and c.relkind = 'r'
            order by c.relname, a.attnum
            """;

    private static final String WAYS = """
            select f.relname as "from", t.relname as "to", k.confdeltype as on_delete,
                   (select string_agg(a.attname, ',' order by n.at)
                    from unnest(k.conkey) with ordinality n (attnum, at)
                    join pg_attribute a on a.attrelid = k.conrelid and a.attnum = n.attnum) as columns,
                   (select string_agg(a.attname, ',' order by n.at)
                    from unnest(k.confkey) with ordinality n (attnum, at)
                    join pg_attribute a on a.attrelid = k.confrelid and a.attnum = n.attnum) as to_columns
            from pg_constraint k
            join pg_class f on f.oid = k.conrelid
            join pg_class t on t.oid = k.confrelid
            where k.contype = 'f' and k.connamespace = current_schema()::regnamespace
            order by f.relname, k.conname
            """;

    private record ColumnRow(String table, Column column, boolean isKey) {}

    static Tables read(JdbcClient database) {
        var columns = database.sql(COLUMNS)
                .query((row, number) -> new ColumnRow(
                        row.getString("table"),
                        new Column(
                                row.getString("name"),
                                row.getString("type"),
                                row.getBoolean("needed"),
                                row.getBoolean("generated")),
                        row.getBoolean("key")))
                .list();
        var ways = database.sql(WAYS)
                .query((row, number) -> new Way(
                        row.getString("from"),
                        Arrays.asList(row.getString("columns").split(",")),
                        row.getString("to"),
                        Arrays.asList(row.getString("to_columns").split(",")),
                        switch (row.getString("on_delete")) {
                            case "c" -> OnDelete.GOES_TOO;
                            case "n" -> OnDelete.FORGETS_IT;
                            default -> OnDelete.DOES_NOT_LET;
                        }))
                .list();
        return new Tables(columns.stream().collect(Collectors.groupingBy(ColumnRow::table)).entrySet().stream()
                .map(entry -> new Table(
                        entry.getKey(),
                        entry.getValue().stream().map(ColumnRow::column).toList(),
                        entry.getValue().stream()
                                .filter(ColumnRow::isKey)
                                .map(it -> it.column().name())
                                .toList(),
                        ways.stream()
                                .filter(way -> way.from().equals(entry.getKey()))
                                .toList()))
                .collect(Collectors.toUnmodifiableMap(Table::name, Function.identity())));
    }

    Table table(String name) {
        return Optional.ofNullable(byName.get(name))
                .orElseThrow(() -> new IllegalArgumentException("There is no table " + name));
    }

    /** The oldest versions did not have all of them. */
    boolean has(String name) {
        return byName.containsKey(name);
    }

    /** All the ways that lead to a table. */
    List<Way> waysTo(String name) {
        return byName.values().stream()
                .flatMap(table -> table.ways().stream())
                .filter(way -> way.to().equals(name))
                .sorted(Comparator.comparing(Way::from)
                        .thenComparing(it -> it.columns().toString()))
                .toList();
    }

    /** This one and all the ones whose rows go with its own when somebody deletes them. */
    Set<String> under(String name) {
        var found = new LinkedHashSet<>(List.of(name));
        var pending = new ArrayDeque<>(found);
        while (!pending.isEmpty()) {
            waysTo(pending.poll()).stream()
                    .filter(way -> way.onDelete() == OnDelete.GOES_TOO)
                    .map(Way::from)
                    .filter(found::add)
                    .forEach(pending::add);
        }
        return found;
    }

    /** First the ones that the others point to, so that each row finds what it needs. One can point to itself. */
    List<String> inOrder(Collection<String> some) {
        var left = new ArrayList<>(some.stream().sorted().toList());
        var ready = new HashSet<String>();
        var ordered = new ArrayList<String>();
        while (!left.isEmpty()) {
            var next = left.stream()
                    .filter(name -> table(name).ways().stream()
                            .map(Way::to)
                            .allMatch(to -> to.equals(name) || !left.contains(to) || ready.contains(to)))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("These tables point to each other: " + left));
            left.remove(next);
            ready.add(next);
            ordered.add(next);
        }
        return ordered;
    }
}
