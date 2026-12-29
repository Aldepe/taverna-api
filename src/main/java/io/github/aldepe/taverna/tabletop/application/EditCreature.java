package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.HealthShown;
import io.github.aldepe.taverna.tabletop.domain.Look;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Stats;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.util.Optional;
import java.util.function.UnaryOperator;

/** The sheet of a creature. The DM can change all of it, and whoever plays with it only its numbers. */
@UseCase
public class EditCreature {

    private final Desk desk;
    private final Looks looks;
    private final Pieces pieces;

    EditCreature(Desk desk, Looks looks, Pieces pieces) {
        this.desk = desk;
        this.looks = looks;
        this.pieces = pieces;
    }

    /** The version is the one that was on the screen, so that nobody undoes what they have not seen. */
    public void look(CampaignId campaign, MapId id, AccountId who, TokenId which, Look look, int version) {
        var turn = desk.turnOfDm(campaign, who);
        var token = turn.tokenOn(turn.open(id), which);
        Desk.mustBeVersion(token.creature().version(), version);
        looks.check(campaign, look);
        save(turn, token, creature -> creature.looking(look));
    }

    /** Without a maximum, nobody counts its points. */
    public void numbers(
            CampaignId campaign,
            MapId id,
            AccountId who,
            TokenId which,
            Optional<Integer> maxHealth,
            Stats stats,
            int version) {
        var turn = desk.turnOf(campaign, who);
        var token = turn.ownTokenOn(turn.open(id), which);
        Desk.mustBeVersion(token.creature().version(), version);
        save(turn, token, creature -> creature.withNumbers(maxHealth, stats));
    }

    public void notes(CampaignId campaign, MapId id, AccountId who, TokenId which, String notes) {
        var turn = desk.turnOfDm(campaign, who);
        save(turn, turn.tokenOn(turn.open(id), which), creature -> creature.withNotes(notes));
    }

    /** What the players see of its health. Without anything, it is shown as the table says. */
    public void healthShown(CampaignId campaign, MapId id, AccountId who, TokenId which, Optional<HealthShown> how) {
        var turn = desk.turnOfDm(campaign, who);
        save(turn, turn.tokenOn(turn.open(id), which), creature -> creature.showingHealth(how));
    }

    private void save(Desk.Turn turn, Token token, UnaryOperator<Creature> change) {
        pieces.save(turn, token.creature(), change.apply(token.creature()));
    }
}
