package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Drawing;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.DrawingsErased;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import java.util.List;

/** Each player erases what is theirs, also while they are not allowed to draw, and the DM erases anything. */
@UseCase
public class Erase {

    private final Desk desk;
    private final DrawingRepositoryPort drawings;
    private final TableEventsPort events;

    Erase(Desk desk, DrawingRepositoryPort drawings, TableEventsPort events) {
        this.desk = desk;
        this.drawings = drawings;
        this.events = events;
    }

    /** What is not there any more is already erased. */
    public void execute(CampaignId campaign, MapId id, AccountId who, DrawingId which) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        drawings.find(which)
                .filter(drawing -> drawing.map().equals(id) && drawing.visibleTo(turn.viewer()))
                .ifPresent(drawing -> {
                    if (!drawing.canBeErasedBy(turn.viewer())) {
                        throw new RefusedException(TabletopProblem.NOT_YOUR_DRAWING);
                    }
                    erase(turn, map, List.of(drawing));
                });
    }

    /** Everything that this person can erase. */
    public void everything(CampaignId campaign, MapId id, AccountId who) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        var mine = drawings.on(id).stream()
                .filter(drawing -> drawing.canBeErasedBy(turn.viewer()))
                .toList();
        if (!mine.isEmpty()) {
            erase(turn, map, mine);
        }
    }

    private void erase(Desk.Turn turn, OpenMap map, List<Drawing> which) {
        drawings.delete(which);
        events.publish(new DrawingsErased(map, turn.stamp(), which));
    }
}
