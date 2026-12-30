package io.github.aldepe.taverna.catalogue.infrastructure.persistence;

import io.github.aldepe.taverna.catalogue.application.EntryRepositoryPort;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Origin;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Own;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.Question;
import io.github.aldepe.taverna.catalogue.domain.Reader;
import io.github.aldepe.taverna.catalogue.domain.SourceId;
import io.github.aldepe.taverna.catalogue.infrastructure.view.SheetJson;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The sheet is saved as a document, and the columns next to it are only for the questions. They always come from the
 * sheet, and this is the only place that writes them.
 */
@Repository
class PostgresEntries implements EntryRepositoryPort {

    private static final String SAVE = """
            insert into entry (id, kind, name, english, sheet, category, level, rarity, classes, other_words,
                               source, book, original_id, covers, ruleset, edition, language, licence, page, synced_at,
                               owner_id, based_on_id, face_id, version)
            values (:id, :kind, :name, :english, cast(:sheet as jsonb), :category, :level, :rarity, :classes,
                    :otherWords, :source, :book, :originalId, cast(:covers as varchar[]), :ruleset, :edition, :language, :licence, :page,
                    :syncedAt, :owner, :basedOn, :face, :version)
            on conflict (id) do update set
                name = excluded.name, english = excluded.english, sheet = excluded.sheet,
                category = excluded.category, level = excluded.level, rarity = excluded.rarity,
                classes = excluded.classes, other_words = excluded.other_words,
                covers = excluded.covers, ruleset = excluded.ruleset, edition = excluded.edition,
                language = excluded.language, licence = excluded.licence, page = excluded.page,
                synced_at = excluded.synced_at, based_on_id = excluded.based_on_id, face_id = excluded.face_id,
                version = excluded.version
            """;

    /**
     * Who can see each thing is the rule of the domain, and here it is part of the question. A name is found while
     * somebody is still writing it, and also in plural. What a text says needs whole words.
     */
    private static final String LOOK = """
            with asked as (select to_tsquery('plain', :beginnings) as beginnings, to_tsquery('story', :words) as query)
            select e.*
            from entry e cross join asked
            where e.kind in (:kinds)
              and (:isTheDm or e.kind <> 'MONSTER')
              and (e.owner_id is null or e.owner_id = :dm)
              and (e.book = '' or exists (select 1 from account_book b where b.account_id = :dm and b.book = e.book))
              and (:anyWords or e.name_words @@ asked.beginnings or e.words @@ asked.query)
              and (:anyCategory or e.category in (:categories))
              and (cast(:from as numeric) is null or e.level >= :from)
              and (cast(:to as numeric) is null or e.level <= :to)
              and (cast(:rarity as varchar) is null or e.rarity = :rarity)
              and (cast(:forClass as varchar) is null or :forClass = any (e.classes))
              and (cast(:language as varchar) is null or e.language = :language or e.owner_id is not null)
              and (cast(:ruleset as varchar) is null or e.ruleset = :ruleset or e.owner_id is not null)
              and (not :onlyOwn or e.owner_id is not null)
            order by not starts_with(unaccent(lower(e.name)), unaccent(lower(:start))),
                     not e.name_words @@ asked.beginnings,
                     case when :anyWords then 0 else ts_rank(e.words, asked.query) end desc,
                     e.name collate "es-x-icu", e.id
            limit :limit
            """;

    private final JdbcClient database;
    private final NamedParameterJdbcOperations batches;
    private final SheetJson json;

    PostgresEntries(JdbcClient database, NamedParameterJdbcOperations batches, SheetJson json) {
        this.database = database;
        this.batches = batches;
        this.json = json;
    }

    @Override
    public Optional<Entry> find(EntryId id) {
        return database.sql("select * from entry where id = :id")
                .param("id", id.value())
                .query((row, number) -> toEntry(row))
                .optional();
    }

    @Override
    public List<Entry> find(Collection<EntryId> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return database.sql("select * from entry where id in (:ids)")
                .param("ids", ids.stream().map(EntryId::value).toList())
                .query((row, number) -> toEntry(row))
                .list();
    }

    @Override
    public List<Entry> look(Reader reader, Question question) {
        var words = question.words();
        return database.sql(LOOK)
                .param("beginnings", all(words, "':*"))
                .param("words", all(words, "'"))
                .param("anyWords", words.isEmpty())
                .param("start", String.join(" ", words))
                .param("kinds", names(question.kinds()))
                .param("isTheDm", reader.isTheDm())
                .param("dm", reader.dm().value())
                .param("anyCategory", question.categories().isEmpty())
                .param("categories", question.categories().isEmpty() ? Set.of("") : question.categories())
                .param("from", question.from().orElse(null), Types.NUMERIC)
                .param("to", question.to().orElse(null), Types.NUMERIC)
                .param("rarity", question.rarity().map(Enum::name).orElse(null), Types.VARCHAR)
                .param("forClass", question.forClass().map(Enum::name).orElse(null), Types.VARCHAR)
                .param("language", question.language().map(Enum::name).orElse(null), Types.VARCHAR)
                .param("ruleset", question.ruleset().orElse(null), Types.VARCHAR)
                .param("onlyOwn", question.onlyOwn())
                .param("limit", question.limit())
                .query((row, number) -> toEntry(row))
                .list();
    }

    private static String all(List<String> words, String end) {
        return words.stream().map(word -> "'" + word + end).collect(Collectors.joining(" & "));
    }

    private static List<String> names(Collection<? extends Enum<?>> values) {
        return values.stream().map(Enum::name).toList();
    }

    @Override
    public Set<String> covered(EntryKind kind) {
        return new HashSet<>(
                database.sql("""
                        select unnest(covers) from entry where kind = :kind and source is not null
                        """).param("kind", kind.name()).query(String.class).list());
    }

    @Override
    public void save(List<Entry> entries) {
        batches.batchUpdate(SAVE, entries.stream().map(this::toColumns).toArray(MapSqlParameterSource[]::new));
    }

    @Override
    public int countOf(AccountId owner) {
        return database.sql("select count(*) from entry where owner_id = :owner")
                .param("owner", owner.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public Map<String, Integer> countOfEachBook() {
        var counts = new HashMap<String, Integer>();
        database.sql("select book, count(*) as many from entry where book <> '' group by book")
                .query(row -> {
                    counts.put(row.getString("book"), row.getInt("many"));
                });
        return counts;
    }

    @Override
    public void delete(EntryId id) {
        database.sql("delete from entry where id = :id").param("id", id.value()).update();
    }

    private MapSqlParameterSource toColumns(Entry entry) {
        var facets = entry.sheet().facets();
        var columns = new MapSqlParameterSource()
                .addValue("id", entry.id().value())
                .addValue("kind", entry.kind().name())
                .addValue("name", entry.name())
                .addValue("english", entry.english())
                .addValue("sheet", json.write(entry.sheet()))
                .addValue("category", facets.category())
                .addValue("level", facets.level().orElse(null), Types.NUMERIC)
                .addValue("rarity", facets.rarity().map(Enum::name).orElse(null), Types.VARCHAR)
                .addValue("classes", names(facets.classes()).toArray(String[]::new), Types.ARRAY, "varchar")
                .addValue("otherWords", facets.words());
        addOrigin(columns, entry.origin());
        return columns;
    }

    private static void addOrigin(MapSqlParameterSource columns, Origin origin) {
        var published = origin instanceof Published some ? Optional.of(some) : Optional.<Published>empty();
        var own = origin instanceof Own some ? Optional.of(some) : Optional.<Own>empty();
        columns.addValue("source", published.map(it -> it.source().name()).orElse(null), Types.VARCHAR)
                .addValue("book", published.map(it -> it.from().book()).orElse(""))
                .addValue("originalId", published.map(Published::originalId).orElse(null), Types.VARCHAR)
                .addValue(
                        "covers",
                        published.map(it -> it.covers().toArray(String[]::new)).orElse(null),
                        Types.ARRAY,
                        "varchar")
                .addValue("ruleset", published.map(Published::ruleset).orElse(null), Types.VARCHAR)
                .addValue("edition", published.map(Published::version).orElse(null), Types.VARCHAR)
                .addValue("language", published.map(it -> it.language().name()).orElse(null), Types.VARCHAR)
                .addValue("licence", published.map(Published::licence).orElse(null), Types.VARCHAR)
                .addValue("page", published.flatMap(Published::page).orElse(null), Types.INTEGER)
                .addValue(
                        "syncedAt",
                        published
                                .map(it -> it.syncedAt().atOffset(ZoneOffset.UTC))
                                .orElse(null),
                        Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("owner", own.map(it -> it.owner().value()).orElse(null), Types.OTHER)
                .addValue(
                        "basedOn", own.flatMap(Own::basedOn).map(EntryId::value).orElse(null), Types.OTHER)
                .addValue("face", own.flatMap(Own::face).map(ImageId::value).orElse(null), Types.OTHER)
                .addValue("version", own.map(Own::version).orElse(0));
    }

    private Entry toEntry(ResultSet row) throws SQLException {
        var kind = EntryKind.valueOf(row.getString("kind"));
        return new Entry(
                new EntryId(row.getObject("id", UUID.class)),
                row.getString("name"),
                row.getString("english"),
                toOrigin(row),
                json.read(kind, row.getString("sheet")));
    }

    private static Origin toOrigin(ResultSet row) throws SQLException {
        var owner = row.getObject("owner_id", UUID.class);
        if (owner != null) {
            return new Own(
                    new AccountId(owner),
                    Optional.ofNullable(row.getObject("based_on_id", UUID.class))
                            .map(EntryId::new),
                    Optional.ofNullable(row.getObject("face_id", UUID.class)).map(ImageId::new),
                    row.getInt("version"));
        }
        return new Published(
                new SourceId(EntrySource.valueOf(row.getString("source")), row.getString("book")),
                row.getString("original_id"),
                Set.of((String[]) row.getArray("covers").getArray()),
                row.getString("ruleset"),
                row.getString("edition"),
                EntryLanguage.valueOf(row.getString("language")),
                row.getString("licence"),
                Optional.ofNullable(row.getObject("page", Integer.class)),
                row.getObject("synced_at", OffsetDateTime.class).toInstant());
    }
}
