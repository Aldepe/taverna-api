package io.github.aldepe.taverna.copies.application;

import io.github.aldepe.taverna.copies.application.CopyRounds.Recovery;
import io.github.aldepe.taverna.copies.application.CopyRounds.Setback;
import io.github.aldepe.taverna.copies.domain.Copy;
import io.github.aldepe.taverna.copies.domain.CopyProblem;
import io.github.aldepe.taverna.identity.Keeper;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.Optional;

/** The copies that there are. Only for whoever looks after Taverna. */
@UseCase
public class ReadCopies {

    private final Keeper keeper;
    private final CopyShelfPort shelf;
    private final CopyRounds rounds;

    public ReadCopies(Keeper keeper, CopyShelfPort shelf, CopyRounds rounds) {
        this.keeper = keeper;
        this.shelf = shelf;
        this.rounds = rounds;
    }

    /** @param possible whether this Taverna can make them, which only its scripts know how to do */
    public record Shelf(
            boolean possible,
            boolean busy,
            Optional<String> otherPlace,
            List<Copy> copies,
            Optional<Setback> setback,
            Optional<Recovery> recovery) {}

    public Shelf execute(AccountId who) {
        keeper.check(who);
        return new Shelf(
                rounds.arePossible(),
                rounds.isBusy(),
                shelf.otherPlace(),
                shelf.all(),
                rounds.setback(),
                rounds.recovery());
    }

    /** Whether somebody can ask for one now. Making it takes too long to wait for it here. */
    public void checkBeforeMaking(AccountId who) {
        keeper.check(who);
        if (!rounds.arePossible()) {
            throw new RefusedException(CopyProblem.COPIES_NOT_POSSIBLE);
        }
        if (rounds.isBusy()) {
            throw new RefusedException(CopyProblem.ALREADY_COPYING);
        }
    }

    public void checkBeforeRecovering(AccountId who, String copy, CampaignId campaign) {
        checkBeforeMaking(who);
        rounds.find(copy, campaign);
    }
}
