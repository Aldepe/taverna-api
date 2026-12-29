package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenChanged;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.time.Clock;
import java.util.Optional;

/** The web chooses the identifier, so sending it twice, because the first answer got lost, puts only one. */
@UseCase
public class PutToken {

    static final int MAX_TOKENS = 500;

    private final Desk desk;
    private final TokenRepositoryPort tokens;
    private final TokenLooks looks;
    private final TableEventsPort events;

    public PutToken(
            CampaignSeats seats,
            GameTableRepositoryPort tables,
            BattleMapRepositoryPort maps,
            TokenRepositoryPort tokens,
            ImageLibrary images,
            TableEventsPort events,
            Clock clock) {
        this.desk = new Desk(seats, tables, maps, clock);
        this.tokens = tokens;
        this.looks = new TokenLooks(seats, images);
        this.events = events;
    }

    public record NewToken(
            TokenId id,
            String name,
            Optional<ImageId> image,
            Point at,
            double size,
            int rotation,
            Optional<AccountId> owner,
            boolean hidden) {}

    public void execute(CampaignId campaign, MapId id, AccountId who, NewToken what) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        var same = tokens.find(what.id());
        if (same.isPresent()) {
            if (!same.get().map().equals(id)) {
                throw new RefusedException(TabletopProblem.TOKEN_NOT_VALID);
            }
            return;
        }
        if (tokens.count(id) >= MAX_TOKENS) {
            throw new RefusedException(TabletopProblem.TOO_MANY_THINGS);
        }
        looks.check(campaign, what.image(), what.owner());
        var token = new Token(
                what.id(),
                id,
                what.name(),
                what.image(),
                map.map().inside(what.at()),
                what.size(),
                what.rotation(),
                what.owner(),
                what.hidden(),
                0);
        tokens.add(token);
        events.publish(new TokenChanged(map, turn.stamp(), who, Optional.empty(), token));
    }
}
