package io.github.aldepe.taverna.dice.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.dice.DiceTray.Piece;
import io.github.aldepe.taverna.dice.DiceTray.Purpose;
import io.github.aldepe.taverna.dice.DiceTray.Throw;
import io.github.aldepe.taverna.dice.domain.DiceProblem;
import io.github.aldepe.taverna.dice.domain.SeenRoll;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Formula;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.Texts;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.List;
import java.util.Optional;

/** Some loose dice, for whatever somebody wants. Only the DM can do it without the others knowing. */
@UseCase
public class RollDice {

    private static final int LONGEST_LABEL = 80;
    private static final int LONGEST_NAME = 40;

    private final CampaignSeats seats;
    private final AccountDirectory accounts;
    private final Cup cup;

    RollDice(CampaignSeats seats, AccountDirectory accounts, Cup cup) {
        this.seats = seats;
        this.accounts = accounts;
        this.cup = cup;
    }

    public SeenRoll execute(
            CampaignId campaign,
            AccountId who,
            RollId id,
            String formula,
            String label,
            boolean secret,
            Optional<Integer> byHand) {
        var dm = seats.asMember(campaign, who).dm();
        if (secret && !dm) {
            throw new RefusedException(DiceProblem.ONLY_THE_DM_HIDES);
        }
        var dice = Formula.parse(formula)
                .filter(it -> !it.dice().isEmpty())
                .orElseThrow(() -> new RefusedException(DiceProblem.FORMULA_NOT_VALID));
        var name = accounts.namesOf(List.of(who)).getOrDefault(who, "");
        var result = cup.roll(
                campaign,
                who,
                new Throw(
                        id,
                        Optional.empty(),
                        name.substring(0, Math.min(name.length(), LONGEST_NAME)),
                        new Purpose(
                                RollKind.FREE,
                                "",
                                label.isBlank() ? "" : Texts.name(label, LONGEST_LABEL, DiceProblem.ROLL_NOT_VALID)),
                        List.of(new Piece("", dice)),
                        Edge.NONE,
                        secret ? Secrecy.ONLY_DM : Secrecy.EVERYBODY,
                        byHand.stream().toList(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty()));
        return result.roll().seenBy(new Viewer(who, dm)).orElseThrow();
    }
}
