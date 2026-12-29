package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.tabletop.domain.GameTable;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import io.github.aldepe.taverna.tabletop.domain.Viewer;
import java.time.Clock;
import java.util.function.UnaryOperator;

/** Where every use case of the table begins: who is asking, and what they can see. */
@Helper
final class Desk {

    private final CampaignSeats seats;
    private final GameTableRepositoryPort tables;
    private final BattleMapRepositoryPort maps;
    private final Clock clock;

    Desk(CampaignSeats seats, GameTableRepositoryPort tables, BattleMapRepositoryPort maps, Clock clock) {
        this.seats = seats;
        this.tables = tables;
        this.maps = maps;
        this.clock = clock;
    }

    Viewer member(CampaignId campaign, AccountId who) {
        return new Viewer(who, seats.asMember(campaign, who).dm());
    }

    /** To look at a map, or for what is not saved. */
    OpenMap open(CampaignId campaign, MapId map, Viewer viewer) {
        return open(tables.read(campaign), map, viewer);
    }

    /** To change something. In each campaign the changes wait for each other, so they have an order. */
    Turn turnOf(CampaignId campaign, AccountId who) {
        return new Turn(member(campaign, who), tables.hold(campaign));
    }

    Turn turnOfDm(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        return new Turn(new Viewer(who, true), tables.hold(campaign));
    }

    /** For a player, a map that is not on the table does not exist. */
    private OpenMap open(GameTable table, MapId id, Viewer viewer) {
        return maps.find(table.campaign(), id)
                .map(map -> new OpenMap(map, table.shows(id)))
                .filter(map -> map.visibleTo(viewer))
                .orElseThrow(() -> new RefusedException(TabletopProblem.MAP_NOT_FOUND));
    }

    final class Turn {

        private final Viewer viewer;
        private GameTable table;

        private Turn(Viewer viewer, GameTable table) {
            this.viewer = viewer;
            this.table = table;
        }

        Viewer viewer() {
            return viewer;
        }

        GameTable table() {
            return table;
        }

        OpenMap open(MapId map) {
            return Desk.this.open(table, map, viewer);
        }

        /** Writes down that there has been a change, and says which one it is. */
        long stamp() {
            return change(same -> same).stamp();
        }

        GameTable change(UnaryOperator<GameTable> how) {
            table = how.apply(table).changedAt(clock.instant());
            tables.save(table);
            return table;
        }
    }

    /** For whoever cannot see it, it is not there. */
    static Token tokenOn(OpenMap map, TokenId id, Viewer viewer, TokenRepositoryPort tokens) {
        return tokens.find(id)
                .filter(token -> token.map().equals(map.id()) && token.visibleTo(viewer))
                .orElseThrow(() -> new RefusedException(TabletopProblem.TOKEN_NOT_FOUND));
    }

    static void mustObey(Token token, Viewer viewer) {
        if (!token.obeys(viewer)) {
            throw new RefusedException(TabletopProblem.NOT_YOUR_TOKEN);
        }
    }

    static void mustBeVersion(Token token, int version) {
        if (token.version() != version) {
            throw new RefusedException(TabletopProblem.TOKEN_CHANGED);
        }
    }
}
