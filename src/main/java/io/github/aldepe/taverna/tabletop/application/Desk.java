package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.GameTable;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import java.time.Clock;
import java.time.Instant;
import java.util.function.UnaryOperator;

/** Where every use case of the table begins: who is asking, what they can see and what they can touch. */
@Helper
final class Desk {

    private final CampaignSeats seats;
    private final GameTableRepositoryPort tables;
    private final BattleMapRepositoryPort maps;
    private final FogRepositoryPort fogs;
    private final TokenRepositoryPort tokens;
    private final CreatureRepositoryPort creatures;
    private final Clock clock;

    Desk(
            CampaignSeats seats,
            GameTableRepositoryPort tables,
            BattleMapRepositoryPort maps,
            FogRepositoryPort fogs,
            TokenRepositoryPort tokens,
            CreatureRepositoryPort creatures,
            Clock clock) {
        this.seats = seats;
        this.tables = tables;
        this.maps = maps;
        this.fogs = fogs;
        this.tokens = tokens;
        this.creatures = creatures;
        this.clock = clock;
    }

    Viewer member(CampaignId campaign, AccountId who) {
        return new Viewer(who, seats.asMember(campaign, who).dm());
    }

    Viewer dm(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        return new Viewer(who, true);
    }

    /** To look at a map, or for what is not saved. */
    OpenMap open(CampaignId campaign, MapId map, Viewer viewer) {
        return open(tables.read(campaign), map, viewer);
    }

    /** To change something. In each campaign the changes wait for each other, so they have an order. */
    Turn turnOf(CampaignId campaign, AccountId who) {
        return new Turn(member(campaign, who), tables.hold(campaign));
    }

    /** The changes wait from now on, before knowing what they are going to be. */
    void hold(CampaignId campaign) {
        tables.hold(campaign);
    }

    Turn turnOfDm(CampaignId campaign, AccountId who) {
        return new Turn(dm(campaign, who), tables.hold(campaign));
    }

    /** What is left to do when somebody is not in the campaign any more. */
    Turn turnAfterLeaving(CampaignId campaign, AccountId who) {
        return new Turn(new Viewer(who, false), tables.hold(campaign));
    }

    /** For a player, a map that is not on the table does not exist. */
    private OpenMap open(GameTable table, MapId id, Viewer viewer) {
        return maps.find(table.campaign(), id)
                .map(map -> new OpenMap(map, table.shows(id), fogs.on(id)))
                .filter(map -> map.visibleTo(viewer))
                .orElseThrow(() -> new RefusedException(TabletopProblem.MAP_NOT_FOUND));
    }

    final class Turn {

        private final Viewer viewer;
        private GameTable table;
        private boolean stamped;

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

        Instant now() {
            return clock.instant();
        }

        OpenMap open(MapId map) {
            return Desk.this.open(table, map, viewer);
        }

        /** Also when whoever has the turn cannot see it: a character can have tokens on other maps. */
        OpenMap mapOf(Token token) {
            var map = maps.find(table.campaign(), token.map()).orElseThrow();
            return new OpenMap(map, table.shows(map.id()), fogs.on(map.id()));
        }

        /** For whoever cannot see it, it is not there. */
        Token tokenOn(OpenMap map, TokenId id) {
            return tokens.find(id)
                    .filter(token -> token.map().equals(map.id()) && token.visibleTo(viewer))
                    .orElseThrow(() -> new RefusedException(TabletopProblem.TOKEN_NOT_FOUND));
        }

        /** To touch it, and not only to look at it. */
        Token ownTokenOn(OpenMap map, TokenId id) {
            var token = tokenOn(map, id);
            if (!token.obeys(viewer)) {
                throw new RefusedException(TabletopProblem.NOT_YOUR_TOKEN);
            }
            return token;
        }

        /** One of the characters, wherever it is. For whoever does not play with it, it does not exist. */
        Creature ownCharacter(CreatureId id) {
            return creatures
                    .find(id)
                    .filter(it -> it.campaign().equals(table.campaign()) && it.isCharacter())
                    .filter(it -> viewer.dm() || it.belongsTo(viewer.account()))
                    .orElseThrow(() -> new RefusedException(TabletopProblem.CHARACTER_NOT_FOUND));
        }

        /**
         * Writes down that there has been a change, and says which one it is. Everything that happens in the same turn is
         * the same change. With a number for each part, a gap would tell a player that something is hidden.
         */
        long stamp() {
            return change(same -> same).stamp();
        }

        GameTable change(UnaryOperator<GameTable> how) {
            var changed = how.apply(table);
            table = stamped ? changed : changed.changedAt(clock.instant());
            stamped = true;
            tables.save(table);
            return table;
        }
    }

    static void mustBeVersion(int current, int expected) {
        if (current != expected) {
            throw new RefusedException(TabletopProblem.TOKEN_CHANGED);
        }
    }
}
