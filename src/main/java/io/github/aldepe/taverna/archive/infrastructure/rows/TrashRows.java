package io.github.aldepe.taverna.archive.infrastructure.rows;

import io.github.aldepe.taverna.archive.application.TrashRowsPort;
import io.github.aldepe.taverna.archive.domain.ArchiveProblem;
import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.archive.domain.Parcel.Link;
import io.github.aldepe.taverna.archive.infrastructure.rows.RowStore.Rows;
import io.github.aldepe.taverna.archive.infrastructure.rows.Tables.Way;
import io.github.aldepe.taverna.images.ImageFiles.Stored;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.RefusedException;
import jakarta.persistence.EntityManager;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** What goes away with something is what the database deletes with it, and that is known by its foreign keys. */
@Component
class TrashRows implements TrashRowsPort {

    /**
     * What a thing uses and may go with it, although the database does not know: the image of a map, or the monsters that
     * were only there.
     */
    private static final Set<String> MAY_GO_TOO = Set.of("image", "creature");

    /** What is happening now. If a scene comes back, it does not go back to the screen of everybody. */
    private static final Set<String> NOW = Set.of("stage", "game_table");

    /** The trash itself is not part of what there was. */
    private static final Set<String> NOT_KEPT = Set.of("trash", "campaign_invitation");

    private final JdbcClient database;
    private final EntityManager entities;
    private final JsonMapper mapper;

    TrashRows(JdbcClient database, EntityManager entities, JsonMapper mapper) {
        this.database = database;
        this.entities = entities;
        this.mapper = mapper;
    }

    private record Pointer(Way way, List<String> key, ObjectNode row) {}

    private static String tableOf(Deletable kind) {
        return switch (kind) {
            case CAMPAIGN -> "campaign";
            case PAGE -> "page";
            case PIECE -> "piece";
            case NOTE -> "note";
            case TIE -> "tie";
            case MAP -> "battle_map";
            case WORLD_MAP -> "world_map";
            case CHARACTER -> "creature";
            case ENTRY -> "entry";
            case IMAGE -> "image";
        };
    }

    @Override
    public Supplier<Parcel> watch(Deletable kind, UUID id) {
        entities.flush();
        var store = new RowStore(database, mapper);
        var before = new Rows();
        store.collect(before, tableOf(kind), List.of(id.toString()), NOT_KEPT);
        if (kind != Deletable.CAMPAIGN) {
            collectWhatMayGoToo(store, before);
        }
        var pointers = pointersTo(store, before);
        return () -> {
            entities.flush();
            return whatHasGone(store, before, pointers);
        };
    }

    private static void collectWhatMayGoToo(RowStore store, Rows rows) {
        for (var table : List.copyOf(rows.tables())) {
            for (var way : store.tables().table(table).ways()) {
                if (MAY_GO_TOO.contains(way.to())) {
                    var used = rows.of(table).stream()
                            .map(row -> RowStore.valueOf(row, way.columns()))
                            .filter(value -> !value.isEmpty() && !rows.has(way.to(), value))
                            .map(List::getFirst)
                            .distinct()
                            .toList();
                    store.collect(rows, way.to(), used, NOT_KEPT);
                }
            }
        }
    }

    private static List<Pointer> pointersTo(RowStore store, Rows rows) {
        var pointers = new ArrayList<Pointer>();
        for (var table : List.copyOf(rows.tables())) {
            for (var found : store.whatForgets(table, rows.of(table), NOW)) {
                var key = store.keyOf(found.getKey().from(), found.getValue());
                if (!rows.has(found.getKey().from(), key)) {
                    pointers.add(new Pointer(found.getKey(), key, found.getValue()));
                }
            }
        }
        return pointers;
    }

    private Parcel whatHasGone(RowStore store, Rows before, List<Pointer> pointers) {
        var gone = new LinkedHashMap<String, List<String>>();
        var stays = new Rows();
        for (var table : before.tables()) {
            var still = store.existing(table, before.keysOf(table));
            var rows = new ArrayList<String>();
            for (var row : before.of(table)) {
                if (still.contains(store.keyOf(table, row))) {
                    stays.add(table, store.keyOf(table, row), row);
                } else {
                    rows.add(row.toString());
                }
            }
            if (!rows.isEmpty()) {
                gone.put(table, rows);
            }
        }
        var links = new ArrayList<Link>();
        for (var pointer : pointers) {
            var way = pointer.way();
            var target = RowStore.valueOf(pointer.row(), way.columns());
            if (!stays.has(way.to(), target)) {
                var column = way.columns().getLast();
                store.find(way.from(), store.tables().table(way.from()).key(), List.of(pointer.key()))
                        .forEach(now -> links.add(new Link(
                                way.from(),
                                keyAsJson(store, way.from(), now),
                                column,
                                pointer.row().get(column).asString(),
                                textOf(now.get(column)))));
            }
        }
        return new Parcel(gone, links);
    }

    private String keyAsJson(RowStore store, String table, ObjectNode row) {
        var key = mapper.createObjectNode();
        store.tables().table(table).key().forEach(column -> key.set(column, row.get(column)));
        return key.toString();
    }

    private static String textOf(JsonNode value) {
        return value == null || value.isNull() ? null : value.asString();
    }

    @Override
    public void putBack(Deletable kind, UUID id, Parcel parcel) {
        entities.flush();
        var store = new RowStore(database, mapper);
        var rows = new Rows();
        parcel.rows()
                .forEach((table, some) ->
                        some.stream().map(store::read).forEach(row -> rows.add(table, store.keyOf(table, row), row)));
        store.prune(rows, (way, values) -> store.existing(way.to(), way.toColumns(), values));
        if (!rows.has(tableOf(kind), List.of(id.toString()))) {
            throw new RefusedException(ArchiveProblem.NOWHERE_TO_GO_BACK);
        }
        try {
            store.insert(rows);
        } catch (DataIntegrityViolationException taken) {
            // Something else has its place now.
            throw new RefusedException(ArchiveProblem.NOWHERE_TO_GO_BACK, taken);
        }
        parcel.links().forEach(link -> restore(store, link));
        // What Hibernate had read before is not what there is now.
        entities.clear();
    }

    /** Only if nobody has decided anything else since then, and if both ends are there. */
    private void restore(RowStore store, Link link) {
        var table = store.tables().table(link.table());
        var column = table.column(link.column());
        var ways = table.ways().stream()
                .filter(way -> way.columns().equals(List.of(link.column())))
                .toList();
        var isThere = ways.stream()
                .allMatch(way -> !store.existing(way.to(), way.toColumns(), Set.of(List.of(link.before())))
                        .isEmpty());
        if (!isThere) {
            return;
        }
        database.sql(("update \"%1$s\" t set \"%2$s\" = cast(:before as %3$s)"
                                + " where to_jsonb(t) @> cast(:key as jsonb)"
                                + " and t.\"%2$s\" is not distinct from cast(:after as %3$s)")
                        .formatted(table.name(), column.name(), column.type()))
                .param("before", link.before())
                .param("key", link.key())
                .param("after", link.after(), Types.VARCHAR)
                .update();
    }

    @Override
    public List<Stored> imagesIn(Parcel parcel) {
        return StoredImages.in(parcel, mapper);
    }
}
