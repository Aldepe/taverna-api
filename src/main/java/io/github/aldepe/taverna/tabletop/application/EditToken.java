package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenChanged;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.util.Optional;

/** What only the DM decides about a token. Hiding it takes it away from the screens of the players. */
@UseCase
public class EditToken {

    private final Desk desk;
    private final TokenRepositoryPort tokens;
    private final TokenLooks looks;
    private final HeldTokens heldTokens;
    private final TableEventsPort events;

    EditToken(Desk desk, TokenLooks looks, HeldTokens heldTokens, TokenRepositoryPort tokens, TableEventsPort events) {
        this.desk = desk;
        this.tokens = tokens;
        this.looks = looks;
        this.heldTokens = heldTokens;
        this.events = events;
    }

    /** The version is the one that was on the screen, so that nobody undoes what they have not seen. */
    public record Changes(
            TokenId id,
            String name,
            Optional<ImageId> image,
            double size,
            Optional<AccountId> owner,
            boolean hidden,
            int version) {}

    public void execute(CampaignId campaign, MapId id, AccountId who, Changes what) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        var token = Desk.tokenOn(map, what.id(), turn.viewer(), tokens);
        Desk.mustBeVersion(token, what.version());
        looks.check(campaign, what.image(), what.owner());
        var saved = tokens.save(token.edited(what.name(), what.image(), what.size(), what.owner(), what.hidden()));
        heldTokens.changed(map, saved);
        events.publish(new TokenChanged(map, turn.stamp(), who, Optional.of(token), saved));
    }
}
