package io.github.aldepe.taverna.archive.infrastructure.rows;

import io.github.aldepe.taverna.archive.application.CampaignRowsPort;
import io.github.aldepe.taverna.archive.application.RowSource;
import io.github.aldepe.taverna.archive.domain.ArchiveProblem;
import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.archive.domain.SavedCampaign.Contents;
import io.github.aldepe.taverna.archive.domain.SavedCampaign.Person;
import io.github.aldepe.taverna.archive.infrastructure.rows.RowStore.Rows;
import io.github.aldepe.taverna.archive.infrastructure.rows.Tables.Way;
import io.github.aldepe.taverna.images.ImageFiles.Stored;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Takes whole campaigns out of a database and puts them in it. It is the same for this one and for the one of a copy. */
final class CampaignRows implements CampaignRowsPort {

    static final String CAMPAIGN = "campaign";
    static final String ACCOUNT = "account";
    static final String ENTRY = "entry";
    private static final String MEMBER = "campaign_member";
    private static final String IMAGE = "image";
    private static final String NOTE = "note";

    /** The trash stays, and so does the secret of the invitation. */
    private static final Set<String> LEFT_BEHIND = Set.of("trash", "campaign_invitation");

    private static final Pattern IDENTIFIER =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    /** What is not of the campaign, but it needs it. */
    private static final Set<String> BROUGHT_ALONG = Set.of(ACCOUNT, ENTRY);

    /** What says where an entry comes from, when somebody has published it. */
    private static final List<String> OF_THE_PUBLISHED = List.of(
            "source", "original_id", "covers", "ruleset", "edition", "language", "licence", "page", "synced_at");

    private final JdbcClient database;
    private final JsonMapper mapper;
    private final Modernizer modernizer;
    private final RowStore store;

    CampaignRows(JdbcClient database, JsonMapper mapper, Modernizer modernizer) {
        this.database = database;
        this.mapper = mapper;
        this.modernizer = modernizer;
        this.store = new RowStore(database, mapper);
    }

    @Override
    public int schema() {
        return database.sql("select max(version::int) from flyway_schema_history where success")
                .query(Integer.class)
                .single();
    }

    @Override
    public Parcel read(CampaignId campaign) {
        var rows = new Rows();
        store.collect(rows, CAMPAIGN, List.of(campaign.toString()), LEFT_BEHIND);
        bringEntries(rows);
        bringPictures(rows);
        nameTheAccounts(rows);
        return parcelOf(rows);
    }

    /** The ones that the rows mention, wherever they do it, and then the ones that those mention. */
    private void bringEntries(Rows rows) {
        if (!store.tables().has(ENTRY)) {
            return;
        }
        var asked = new HashSet<String>();
        while (true) {
            var mentioned = rows.tables().stream()
                    .flatMap(table -> rows.of(table).stream())
                    .flatMap(CampaignRows::othersIn)
                    .filter(asked::add)
                    .map(List::of)
                    .toList();
            var found = store.find(ENTRY, List.of("id"), mentioned);
            if (found.isEmpty()) {
                return;
            }
            found.forEach(row -> rows.add(ENTRY, store.keyOf(ENTRY, row), row));
        }
    }

    private static Stream<String> othersIn(Row row) {
        var own = row.value("id");
        return IDENTIFIER
                .matcher(row.toString())
                .results()
                .map(MatchResult::group)
                .filter(id -> !id.equals(own));
    }

    /** The face of a monster is of its DM and not of the campaign, but its tokens have it. */
    private void bringPictures(Rows rows) {
        store.find(IMAGE, List.of("id"), List.copyOf(pointedAt(rows, IMAGE)))
                .forEach(row -> rows.add(IMAGE, store.keyOf(IMAGE, row), row));
    }

    /** What the rows need from a table and is not one of them. */
    private Set<List<String>> pointedAt(Rows rows, String target) {
        return rows.tables().stream()
                .flatMap(table -> store.tables().table(table).ways().stream()
                        .filter(way -> way.to().equals(target))
                        .flatMap(way -> rows.of(table).stream().map(row -> row.values(way.columns()))))
                .filter(value -> !value.isEmpty() && !rows.has(target, value))
                .collect(Collectors.toSet());
    }

    /** The rows need somebody to be of, but nobody has to know their addresses, and much less their passwords. */
    private void nameTheAccounts(Rows rows) {
        for (var account : store.find(ACCOUNT, List.of("id"), List.copyOf(pointedAt(rows, ACCOUNT)))) {
            var nobody = store.with(
                    ACCOUNT,
                    account,
                    open -> open.put("email", account.value("id") + "@taverna.invalid")
                            .put("password_hash", "-")
                            .put("keeper", false));
            rows.add(ACCOUNT, store.keyOf(ACCOUNT, nobody), nobody);
        }
    }

    private static Parcel parcelOf(Rows rows) {
        var all = new LinkedHashMap<String, List<String>>();
        rows.tables()
                .forEach(table -> all.put(
                        table, rows.of(table).stream().map(Row::toString).toList()));
        return new Parcel(all, List.of());
    }

    @Override
    public String nameOf(Parcel parcel) {
        return the(parcel, CAMPAIGN).get("name").asString();
    }

    private ObjectNode the(Parcel parcel, String table) {
        if (parcel.count(table) != 1) {
            throw new RefusedException(ArchiveProblem.FILE_NOT_VALID);
        }
        return store.open(parcel.of(table).getFirst());
    }

    @Override
    public List<Person> peopleIn(Parcel parcel) {
        var names = parcel.of(ACCOUNT).stream()
                .map(store::open)
                .collect(Collectors.toMap(
                        row -> row.get("id").asString(), row -> row.get("name").asString()));
        return parcel.of(MEMBER).stream()
                .map(store::open)
                .sorted(Comparator.comparing((ObjectNode row) -> !isDm(row))
                        .thenComparing(row -> row.get("joined_at").asString()))
                .map(row -> new Person(
                        accountIn(row), names.get(row.get("account_id").asString()), isDm(row)))
                .toList();
    }

    private boolean isDm(Row member) {
        return isDm(store.open(member.toString()));
    }

    private static boolean isDm(ObjectNode member) {
        return member.get("role").asString().equals("DM");
    }

    private static AccountId accountIn(ObjectNode member) {
        return new AccountId(UUID.fromString(member.get("account_id").asString()));
    }

    @Override
    public Contents contentsOf(Parcel parcel) {
        var characters = parcel.of("creature").stream()
                .map(store::open)
                .filter(row -> !row.get("owner_id").isNull()
                        || !row.get("bond").asString().equals("NONE"))
                .count();
        return new Contents(
                parcel.count("page"),
                parcel.count("battle_map") + parcel.count("world_map"),
                parcel.count(IMAGE),
                (int) characters,
                parcel.count("tie"),
                parcel.count(NOTE));
    }

    @Override
    public List<Stored> imagesIn(Parcel parcel) {
        return StoredImages.in(parcel, mapper);
    }

    @Override
    public RowSource modernised(RowSource rows, int schema) {
        return schema == schema() ? rows : modernizer.modernise(rows, schema);
    }

    @Override
    public Planted plant(RowSource rows, AccountId dm, Set<AccountId> players) {
        var before = rowsOf(rows);
        var images = StoredImages.in(before.of(IMAGE), mapper);
        var here = whatIsHere(before, dm);
        var ids = newIdentifiers(before, here, dm);
        var now = renamed(before, here, ids);
        seat(now, dm, players);
        belongTo(now, dm);
        giveTheNotesToTheDm(now, dm, players);
        store.prune(now, (way, values) -> beyond(way, values, dm, players));
        try {
            store.insert(now);
        } catch (DataAccessException nonsense) {
            throw new RefusedException(ArchiveProblem.FILE_NOT_VALID, nonsense);
        }
        var campaign = now.of(CAMPAIGN).iterator().next().value("id");
        return new Planted(new CampaignId(UUID.fromString(campaign)), moved(images, now, ids));
    }

    /**
     * Only the tables of a campaign. A file can say whatever it wants, and with another one somebody could write a session
     * for themselves.
     */
    private Rows rowsOf(RowSource source) {
        var ofACampaign = store.tables().under(CAMPAIGN);
        var rows = store.rowsOf(what -> source.forEach((table, row) -> {
            if (!ofACampaign.contains(table) && !BROUGHT_ALONG.contains(table) || LEFT_BEHIND.contains(table)) {
                throw new RefusedException(ArchiveProblem.FILE_NOT_VALID);
            }
            what.accept(table, row);
        }));
        if (rows.of(CAMPAIGN).size() != 1 || rows.tables().stream().anyMatch(table -> hasOddIdentifiers(rows, table))) {
            throw new RefusedException(ArchiveProblem.FILE_NOT_VALID);
        }
        return rows;
    }

    /** The database understands more ways of writing one, and then nobody would see that it has to change. */
    private boolean hasOddIdentifiers(Rows rows, String table) {
        var identifiers = store.tables().table(table).identifiers();
        return rows.of(table).stream()
                .flatMap(row -> identifiers.stream().map(row::value))
                .anyMatch(id -> !id.isEmpty() && !IDENTIFIER.matcher(id).matches());
    }

    /**
     * What this person can already use here, and so it stays as it is: the entries of the books, which have the same
     * identifier everywhere, and what they have written themselves with its pictures.
     */
    private Set<List<String>> whatIsHere(Rows rows, AccountId dm) {
        var here = new HashSet<>(known(rows.keysOf(ENTRY), dm));
        here.addAll(picturesOf(dm, rows.keysOf(IMAGE)));
        return here;
    }

    private Set<List<String>> known(Set<List<String>> entries, AccountId dm) {
        return store.find(ENTRY, List.of("id"), List.copyOf(entries)).stream()
                .filter(row -> row.value("owner_id").isEmpty() || isOf(dm, row.value("owner_id")))
                .map(row -> List.of(row.value("id")))
                .collect(Collectors.toSet());
    }

    private Set<List<String>> picturesOf(AccountId dm, Set<List<String>> images) {
        return store.find(IMAGE, List.of("id"), List.copyOf(images)).stream()
                .filter(row -> isOf(dm, row.value("account_id")))
                .map(row -> List.of(row.value("id")))
                .collect(Collectors.toSet());
    }

    private static boolean isOf(AccountId dm, String account) {
        return account.equals(dm.toString());
    }

    /** Nothing in the new campaign is called as before, so it has nothing to do with the one that it came from. */
    private Map<String, String> newIdentifiers(Rows rows, Set<List<String>> here, AccountId dm) {
        var ids = new HashMap<String, String>();
        for (var table : rows.tables()) {
            if (!table.equals(ACCOUNT)) {
                rows.of(table).stream()
                        .map(row -> row.value("id"))
                        .filter(id -> !id.isEmpty() && !here.contains(List.of(id)))
                        .forEach(id -> ids.put(id, UUID.randomUUID().toString()));
            }
        }
        cutLooseEnds(rows, here, ids, dm);
        var before = theDmOf(rows);
        if (!before.equals(dm.toString())) {
            // Whoever was a player and brings the campaign is its DM now, and what they had as a player is of nobody.
            ids.put(dm.toString(), UUID.randomUUID().toString());
            ids.put(before, dm.toString());
        }
        return ids;
    }

    /** What has no foreign key can point to something that is not in the file, and here that could be of somebody else. */
    private void cutLooseEnds(Rows rows, Set<List<String>> here, Map<String, String> ids, AccountId dm) {
        for (var table : rows.tables()) {
            for (var column : store.tables().table(table).loose()) {
                var lost = rows.of(table).stream()
                        .map(row -> row.value(column))
                        .filter(id -> !id.isEmpty() && !ids.containsKey(id) && !here.contains(List.of(id)))
                        .map(List::of)
                        .collect(Collectors.toSet());
                lost.removeAll(known(lost, dm));
                lost.forEach(id -> ids.put(id.getFirst(), UUID.randomUUID().toString()));
            }
        }
    }

    private String theDmOf(Rows rows) {
        return rows.of(MEMBER).stream()
                .filter(this::isDm)
                .map(row -> row.value("account_id"))
                .findFirst()
                .orElseThrow(() -> new RefusedException(ArchiveProblem.FILE_NOT_VALID));
    }

    /**
     * In the whole text of each row, because the sheets and the texts also mention the others. The rows of before go away
     * as there are new ones.
     */
    private Rows renamed(Rows before, Set<List<String>> here, Map<String, String> ids) {
        var now = new Rows();
        for (var table : List.copyOf(before.tables())) {
            for (var row : before.take(table)) {
                if (table.equals(ACCOUNT) || here.contains(store.keyOf(table, row))) {
                    continue;
                }
                var text = IDENTIFIER
                        .matcher(row.toString())
                        .replaceAll(found -> ids.getOrDefault(found.group(), found.group()));
                var renamed = store.read(table, text);
                now.add(table, store.keyOf(table, renamed), renamed);
            }
        }
        return now;
    }

    private void seat(Rows rows, AccountId dm, Set<AccountId> players) {
        var seated = players.stream().map(AccountId::toString).collect(Collectors.toSet());
        rows.of(MEMBER)
                .removeIf(member -> isDm(member)
                        ? !isOf(dm, member.value("account_id"))
                        : !seated.contains(member.value("account_id")));
    }

    /** What was in a book that is not here becomes something that the DM has, and so do the faces of their monsters. */
    private void belongTo(Rows rows, AccountId dm) {
        rows.change(
                ENTRY,
                entry -> store.with(ENTRY, entry, open -> {
                    OF_THE_PUBLISHED.forEach(open::putNull);
                    open.put("book", "").put("owner_id", dm.toString());
                }));
        rows.change(
                IMAGE,
                image -> image.value("campaign_id").isEmpty()
                        ? store.with(IMAGE, image, open -> open.put("account_id", dm.toString()))
                        : image);
    }

    /** What somebody wrote stays when they do not come back. The DM could already read it, and it is theirs from now on. */
    private void giveTheNotesToTheDm(Rows rows, AccountId dm, Set<AccountId> players) {
        var writers = players.stream().map(AccountId::toString).collect(Collectors.toSet());
        rows.change(
                NOTE,
                note -> writers.contains(note.value("author_id"))
                        ? note
                        : store.with(NOTE, note, open -> open.put("author_id", dm.toString())));
    }

    /** Outside of what comes in the file, the rows can only point to who is in the campaign and to what they can use. */
    private Set<List<String>> beyond(Way way, Set<List<String>> values, AccountId dm, Set<AccountId> players) {
        return switch (way.to()) {
            case ACCOUNT ->
                Stream.concat(Stream.of(dm), players.stream())
                        .map(account -> List.of(account.toString()))
                        .collect(Collectors.toSet());
            case ENTRY -> known(values, dm);
            case IMAGE -> picturesOf(dm, values);
            default -> Set.of();
        };
    }

    private List<Moved> moved(List<Stored> before, Rows now, Map<String, String> ids) {
        var images = StoredImages.in(now.of(IMAGE), mapper).stream()
                .collect(Collectors.toMap(image -> image.id().toString(), image -> image));
        return before.stream()
                .filter(image -> images.containsKey(ids.getOrDefault(image.id().toString(), "")))
                .map(image -> new Moved(image, images.get(ids.get(image.id().toString()))))
                .toList();
    }
}
