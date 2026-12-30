package io.github.aldepe.taverna.dice.application;

import io.github.aldepe.taverna.dice.DiceTray;
import io.github.aldepe.taverna.dice.domain.Roll;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.Optional;

/** What the other modules can do with the dice. */
@UseCase
public class LendTray implements DiceTray {

    private final Cup cup;
    private final RollRepositoryPort rolls;
    private final RollEventsPort events;

    LendTray(Cup cup, RollRepositoryPort rolls, RollEventsPort events) {
        this.cup = cup;
        this.rolls = rolls;
        this.events = events;
    }

    @Override
    public Thrown roll(CampaignId campaign, AccountId who, Throw what) {
        var result = cup.roll(campaign, who, what);
        var roll = result.roll();
        return new Thrown(
                roll.id(), roll.total(), roll.natural(), roll.aim().flatMap(aim -> aim.outcome()), result.again());
    }

    @Override
    public Optional<Pending> pending(CampaignId campaign, RollId id) {
        return unsettled(campaign, id)
                .map(roll -> new Pending(
                        roll.kind(), roll.total(), roll.aim().orElseThrow().token()));
    }

    @Override
    public void settle(CampaignId campaign, RollId id, Portion portion) {
        unsettled(campaign, id).map(roll -> roll.settled(portion)).ifPresent(roll -> {
            rolls.settle(roll);
            events.settled(roll);
        });
    }

    private Optional<Roll> unsettled(CampaignId campaign, RollId id) {
        return rolls.find(id)
                .filter(roll -> roll.campaign().equals(campaign))
                .filter(roll -> switch (roll.kind()) {
                    case DAMAGE, HEALING, TEMPORARY -> true;
                    default -> false;
                })
                .filter(roll ->
                        roll.aim().filter(aim -> aim.portion().isEmpty()).isPresent());
    }
}
