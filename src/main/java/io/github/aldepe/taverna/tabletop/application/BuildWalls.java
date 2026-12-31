package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.WallsBuilt;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.WallsGone;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Wall;
import io.github.aldepe.taverna.tabletop.domain.WallId;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** What stops the eyes of the characters. After each change they look around again, and see further or less far. */
@UseCase
public class BuildWalls {

    static final int MAX_WALLS = 2000;

    private final Desk desk;
    private final WallRepositoryPort walls;
    private final Lookout lookout;
    private final TableEventsPort events;

    BuildWalls(Desk desk, WallRepositoryPort walls, Lookout lookout, TableEventsPort events) {
        this.desk = desk;
        this.walls = walls;
        this.lookout = lookout;
        this.events = events;
    }

    public record NewWall(WallId id, Point from, Point to, Wall.Kind kind, boolean open) {}

    /** The web chooses the identifiers, so the ones that were already there are not built twice. */
    public void build(CampaignId campaign, MapId id, AccountId who, List<NewWall> what) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        var there = walls.on(id);
        var known = there.stream().map(Wall::id).collect(Collectors.toSet());
        var added = what.stream()
                .filter(wall -> known.add(wall.id()))
                .map(wall -> on(map, wall))
                .toList();
        if (there.size() + added.size() > MAX_WALLS) {
            throw new RefusedException(TabletopProblem.TOO_MANY_THINGS);
        }
        if (!added.isEmpty()) {
            walls.add(added);
            events.publish(new WallsBuilt(map, turn.stamp(), added));
            lookout.look(turn, map);
        }
    }

    private static Wall on(OpenMap map, NewWall wall) {
        return new Wall(
                wall.id(),
                map.id(),
                map.map().inside(wall.from()),
                map.map().inside(wall.to()),
                wall.kind(),
                wall.open());
    }

    /** What is not there any more has already been taken away. */
    public void demolish(CampaignId campaign, MapId id, AccountId who, Set<WallId> which) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        var gone =
                walls.on(id).stream().filter(wall -> which.contains(wall.id())).toList();
        if (!gone.isEmpty()) {
            walls.delete(gone);
            events.publish(
                    new WallsGone(map, turn.stamp(), gone.stream().map(Wall::id).toList()));
            lookout.look(turn, map);
        }
    }

    public void open(CampaignId campaign, MapId id, AccountId who, WallId which, boolean open) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        var door = walls.on(id).stream()
                .filter(wall -> wall.id().equals(which))
                .findFirst()
                .orElseThrow(() -> new RefusedException(TabletopProblem.WALL_NOT_FOUND))
                .opened(open);
        walls.save(door);
        events.publish(new WallsBuilt(map, turn.stamp(), List.of(door)));
        lookout.look(turn, map);
    }
}
