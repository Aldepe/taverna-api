package io.github.aldepe.taverna.atlas.infrastructure.persistence;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;

import io.github.aldepe.taverna.atlas.application.AtlasRepositoryPort;
import io.github.aldepe.taverna.atlas.domain.Banner;
import io.github.aldepe.taverna.atlas.domain.Explored;
import io.github.aldepe.taverna.atlas.domain.Mark;
import io.github.aldepe.taverna.atlas.domain.Pin;
import io.github.aldepe.taverna.atlas.domain.Route;
import io.github.aldepe.taverna.atlas.domain.Route.Surface;
import io.github.aldepe.taverna.atlas.domain.RouteId;
import io.github.aldepe.taverna.atlas.domain.Spot;
import io.github.aldepe.taverna.atlas.domain.WorldMap;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.shared.PageId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PostgresAtlas implements AtlasRepositoryPort {

    private final JdbcClient database;

    PostgresAtlas(JdbcClient database) {
        this.database = database;
    }

    /** The row has to be there to be locked, also the first time. */
    @Override
    public void hold(CampaignId campaign) {
        database.sql("insert into atlas (campaign_id) values (:campaign) on conflict do nothing")
                .param("campaign", campaign.value())
                .update();
        database.sql("select 1 from atlas where campaign_id = :campaign for update")
                .param("campaign", campaign.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public Optional<Banner> banner(CampaignId campaign) {
        return database.sql("select * from atlas where campaign_id = :campaign and map_id is not null")
                .param("campaign", campaign.value())
                .query((row, number) -> new Banner(
                        new WorldMapId(row.getObject("map_id", UUID.class)), spotOf(row), pageIn(row, "place_id")))
                .optional();
    }

    @Override
    public void carry(CampaignId campaign, Optional<Banner> banner) {
        database.sql("update atlas set map_id = :map, x = :x, y = :y, place_id = :place where campaign_id = :campaign")
                .param("campaign", campaign.value())
                .param("map", banner.map(it -> it.map().value()).orElse(null))
                .param("x", banner.map(it -> it.at().x()).orElse(0.0))
                .param("y", banner.map(it -> it.at().y()).orElse(0.0))
                .param("place", banner.flatMap(Banner::place).map(PageId::value).orElse(null))
                .update();
    }

    @Override
    public List<WorldMap> in(CampaignId campaign) {
        return database.sql("select * from world_map where campaign_id = :campaign order by created_at, id")
                .param("campaign", campaign.value())
                .query((row, number) -> toMap(row))
                .list();
    }

    @Override
    public Optional<WorldMap> find(CampaignId campaign, WorldMapId id) {
        return database.sql("select * from world_map where campaign_id = :campaign and id = :id")
                .param("campaign", campaign.value())
                .param("id", id.value())
                .query((row, number) -> toMap(row))
                .optional();
    }

    @Override
    public void add(WorldMap map) {
        write(map, """
                insert into world_map (id, campaign_id, name, image_id, width, height, place_id, kilometres, shown,
                                       explored, reach, created_at, version)
                values (:id, :campaign, :name, :image, :width, :height, :place, :kilometres, :shown,
                        :explored, :reach, :created, :version)
                """);
    }

    @Override
    public void save(WorldMap map) {
        write(map, """
                update world_map set name = :name, place_id = :place, kilometres = :kilometres, shown = :shown,
                                     explored = :explored, reach = :reach, version = :version
                where id = :id
                """);
    }

    private void write(WorldMap map, String sql) {
        database.sql(sql)
                .param("id", map.id().value())
                .param("campaign", map.campaign().value())
                .param("name", map.name())
                .param("image", map.image().value())
                .param("width", map.width())
                .param("height", map.height())
                .param("place", map.place().map(PageId::value).orElse(null))
                .param("kilometres", map.kilometres().orElse(null))
                .param("shown", map.shown())
                .param("explored", map.explored().map(it -> it.area().toBytes()).orElse(null))
                .param("reach", map.explored().map(Explored::reach).orElse(null))
                .param("created", map.createdAt().atOffset(ZoneOffset.UTC))
                .param("version", map.version())
                .update();
    }

    @Override
    public void delete(WorldMapId id) {
        database.sql("delete from world_map where id = :id")
                .param("id", id.value())
                .update();
    }

    private static WorldMap toMap(ResultSet row) throws SQLException {
        var width = row.getInt("width");
        var height = row.getInt("height");
        var explored = row.getBytes("explored");
        return new WorldMap(
                new WorldMapId(row.getObject("id", UUID.class)),
                new CampaignId(row.getObject("campaign_id", UUID.class)),
                row.getString("name"),
                new ImageId(row.getObject("image_id", UUID.class)),
                width,
                height,
                pageIn(row, "place_id"),
                Optional.ofNullable(row.getObject("kilometres", Double.class)),
                row.getBoolean("shown"),
                explored == null
                        ? Optional.empty()
                        : Optional.of(
                                new Explored(Area.of(Mesh.over(width, height), explored), row.getDouble("reach"))),
                row.getObject("created_at", OffsetDateTime.class).toInstant(),
                row.getInt("version"));
    }

    @Override
    public Map<WorldMapId, List<Pin>> pinsIn(CampaignId campaign) {
        return byMap(database.sql("""
                        select p.* from world_pin p join world_map m on m.id = p.map_id
                        where m.campaign_id = :campaign order by p.map_id, p.place_id
                        """)
                .param("campaign", campaign.value())
                .query((row, number) -> Map.entry(mapIn(row), toPin(row)))
                .list());
    }

    @Override
    public List<Pin> pinsOn(WorldMapId map) {
        return database.sql("select * from world_pin where map_id = :map order by place_id")
                .param("map", map.value())
                .query((row, number) -> toPin(row))
                .list();
    }

    @Override
    public void put(WorldMapId map, Pin pin) {
        database.sql("""
                        insert into world_pin (map_id, place_id, x, y, mark, size, turn)
                        values (:map, :place, :x, :y, :mark, :size, :turn)
                        on conflict (map_id, place_id) do update set
                            x = excluded.x, y = excluded.y, mark = excluded.mark, size = excluded.size,
                            turn = excluded.turn
                        """)
                .param("map", map.value())
                .param("place", pin.place().value())
                .param("x", pin.at().x())
                .param("y", pin.at().y())
                .param("mark", pin.mark().name())
                .param("size", pin.size())
                .param("turn", pin.turn())
                .update();
    }

    @Override
    public void takeOut(WorldMapId map, PageId place) {
        database.sql("delete from world_pin where map_id = :map and place_id = :place")
                .param("map", map.value())
                .param("place", place.value())
                .update();
    }

    private static Pin toPin(ResultSet row) throws SQLException {
        return new Pin(
                new PageId(row.getObject("place_id", UUID.class)),
                spotOf(row),
                Mark.valueOf(row.getString("mark")),
                row.getInt("size"),
                row.getInt("turn"));
    }

    @Override
    public Map<WorldMapId, List<Route>> routesIn(CampaignId campaign) {
        return byMap(database.sql("""
                        select r.* from world_route r join world_map m on m.id = r.map_id
                        where m.campaign_id = :campaign order by r.map_id, r.id
                        """)
                .param("campaign", campaign.value())
                .query((row, number) -> Map.entry(mapIn(row), toRoute(row)))
                .list());
    }

    @Override
    public List<Route> routesOn(WorldMapId map) {
        return database.sql("select * from world_route where map_id = :map order by id")
                .param("map", map.value())
                .query((row, number) -> toRoute(row))
                .list();
    }

    /** One of another map with the same identifier stays as it was. */
    @Override
    public void put(WorldMapId map, Route route) {
        database.sql("""
                        insert into world_route (id, map_id, from_id, to_id, bends, surface)
                        values (:id, :map, :from, :to, :bends, :surface)
                        on conflict (id) do update set
                            from_id = excluded.from_id, to_id = excluded.to_id, bends = excluded.bends,
                            surface = excluded.surface
                        where world_route.map_id = excluded.map_id
                        """)
                .param("id", route.id().value())
                .param("map", map.value())
                .param("from", route.from().value())
                .param("to", route.to().value())
                .param(
                        "bends",
                        route.bends().stream()
                                .flatMap(spot -> Stream.of(spot.x(), spot.y()))
                                .mapToDouble(Double::doubleValue)
                                .toArray())
                .param("surface", route.surface().name())
                .update();
    }

    @Override
    public void delete(WorldMapId map, RouteId route) {
        database.sql("delete from world_route where map_id = :map and id = :id")
                .param("map", map.value())
                .param("id", route.value())
                .update();
    }

    private static Route toRoute(ResultSet row) throws SQLException {
        var bends = (Double[]) row.getArray("bends").getArray();
        return new Route(
                new RouteId(row.getObject("id", UUID.class)),
                new PageId(row.getObject("from_id", UUID.class)),
                new PageId(row.getObject("to_id", UUID.class)),
                IntStream.range(0, bends.length / 2)
                        .mapToObj(i -> new Spot(bends[2 * i], bends[2 * i + 1]))
                        .toList(),
                Surface.valueOf(row.getString("surface")));
    }

    @Override
    public boolean shows(ImageId image) {
        return database.sql(
                        "select exists (select 1 from world_map where image_id = :image and shown and explored is null)")
                .param("image", image.value())
                .query(Boolean.class)
                .single();
    }

    private static WorldMapId mapIn(ResultSet row) throws SQLException {
        return new WorldMapId(row.getObject("map_id", UUID.class));
    }

    private static Spot spotOf(ResultSet row) throws SQLException {
        return new Spot(row.getDouble("x"), row.getDouble("y"));
    }

    private static Optional<PageId> pageIn(ResultSet row, String column) throws SQLException {
        return Optional.ofNullable(row.getObject(column, UUID.class)).map(PageId::new);
    }

    private static <T> Map<WorldMapId, List<T>> byMap(List<Entry<WorldMapId, T>> rows) {
        return rows.stream().collect(groupingBy(Entry::getKey, mapping(Entry::getValue, toList())));
    }
}
