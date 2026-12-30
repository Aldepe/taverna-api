package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Something that the DM asks several to roll. When there is some damage waiting for it, whoever passes gets half of it, or
 * nothing. If it is blind, the ones who roll do not see what comes out.
 */
public record Request(
        UUID id,
        CampaignId campaign,
        RollKind kind,
        String key,
        String label,
        Optional<Integer> difficulty,
        boolean blind,
        Optional<Damage> damage,
        List<Asked> asked,
        Instant at) {

    private static final int MOST_ASKED = 60;
    private static final int LONGEST_LABEL = 120;
    private static final int HARDEST = 99;

    /** What is going to happen to the ones who do not pass, and whether the others get half of it. */
    public record Damage(Optional<RollId> roll, int amount, String type, boolean half) {}

    /** One of them. A monster is played by nobody, so its roll is already there from the beginning. */
    public record Asked(
            CreatureId creature,
            Optional<TokenId> token,
            Optional<AccountId> owner,
            String name,
            Optional<Result> result) {

        private Asked with(Result newResult) {
            return new Asked(creature, token, owner, name, Optional.of(newResult));
        }
    }

    /** The one of a monster is in no log. */
    public record Result(Optional<RollId> roll, int total, int natural) {}

    public Request {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(damage, "damage");
        Objects.requireNonNull(at, "at");
        asked = List.copyOf(asked);
        if (asked.isEmpty()
                || asked.size() > MOST_ASKED
                || label.length() > LONGEST_LABEL
                || difficulty.filter(it -> it < 0 || it > HARDEST).isPresent()) {
            throw new RefusedException(HeroProblem.HERO_NOT_VALID);
        }
    }

    /** Whoever has already rolled does not do it again. */
    public Optional<Asked> waitingFor(CreatureId creature) {
        return asked.stream()
                .filter(each ->
                        each.creature().equals(creature) && each.result().isEmpty())
                .findFirst();
    }

    public Request answeredBy(CreatureId creature, Result result) {
        var who = waitingFor(creature).orElseThrow(() -> new RefusedException(HeroProblem.REQUEST_NOT_FOUND));
        return new Request(
                id,
                campaign,
                kind,
                key,
                label,
                difficulty,
                blind,
                damage,
                asked.stream()
                        .map(each -> each.equals(who) ? each.with(result) : each)
                        .toList(),
                at);
    }

    /** A player only finds out about what is for them, and not about who else has to do it or how hard it is. */
    public Optional<SeenRequest> seenBy(Viewer viewer) {
        if (viewer.dm()) {
            return Optional.of(SeenRequest.of(this, asked, true));
        }
        var theirs = asked.stream()
                .filter(each -> each.owner().filter(viewer.account()::equals).isPresent())
                .toList();
        return theirs.isEmpty() ? Optional.empty() : Optional.of(SeenRequest.of(this, theirs, false));
    }
}
