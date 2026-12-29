package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Drawing;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import io.github.aldepe.taverna.tabletop.domain.DrawingKind;
import io.github.aldepe.taverna.tabletop.domain.Ink;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.DrawingAdded;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

/** The web chooses the identifier, so sending it twice, because the first answer got lost, draws only one. */
@UseCase
public class Draw {

    static final int MAX_DRAWINGS = 2000;

    private final Desk desk;
    private final DrawingRepositoryPort drawings;
    private final TableEventsPort events;
    private final Clock clock;

    public Draw(
            CampaignSeats seats,
            GameTableRepositoryPort tables,
            BattleMapRepositoryPort maps,
            DrawingRepositoryPort drawings,
            TableEventsPort events,
            Clock clock) {
        this.desk = new Desk(seats, tables, maps, clock);
        this.drawings = drawings;
        this.events = events;
        this.clock = clock;
    }

    /** Only the DM can draw something that the players do not see. */
    public record NewDrawing(
            DrawingId id, DrawingKind kind, List<Point> points, String words, Ink ink, boolean hidden) {}

    public void execute(CampaignId campaign, MapId id, AccountId who, NewDrawing what) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        var viewer = turn.viewer();
        if (!viewer.dm() && !turn.table().playersDraw()) {
            throw new RefusedException(TabletopProblem.PLAYERS_CANNOT_DRAW);
        }
        var same = drawings.find(what.id());
        if (same.isPresent()) {
            if (!same.get().map().equals(id) || !same.get().canBeErasedBy(viewer)) {
                throw new RefusedException(TabletopProblem.DRAWING_NOT_VALID);
            }
            return;
        }
        if (drawings.count(id) >= MAX_DRAWINGS) {
            throw new RefusedException(TabletopProblem.TOO_MANY_THINGS);
        }
        var drawing = new Drawing(
                what.id(),
                id,
                Optional.of(who),
                what.kind(),
                what.points().stream().map(map.map()::inside).toList(),
                what.words(),
                what.ink(),
                what.hidden() && viewer.dm(),
                clock.instant());
        drawings.add(drawing);
        events.publish(new DrawingAdded(map, turn.stamp(), drawing));
    }
}
