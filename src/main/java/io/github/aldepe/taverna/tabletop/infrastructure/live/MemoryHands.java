package io.github.aldepe.taverna.tabletop.infrastructure.live;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.application.HandsPort;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * It lives in memory because there is only one server, and it is only true for as long as somebody is playing. With
 * several, it would have to be in a place they share.
 */
@Component
class MemoryHands implements HandsPort {

    /** The web says from time to time that it still has it. If it forgets to let go, this gives the token back. */
    static final Duration FORGOTTEN = Duration.ofMinutes(1);

    private final Map<TokenId, Grip> grips = new ConcurrentHashMap<>();
    private final Clock clock;

    MemoryHands(Clock clock) {
        this.clock = clock;
    }

    private record Grip(Held held, Instant last) {

        boolean isOf(Hand hand) {
            return held.hand().equals(hand);
        }

        boolean isForgottenAt(Instant now) {
            return last.plus(FORGOTTEN).isBefore(now);
        }
    }

    @Override
    public boolean take(Held token) {
        var now = clock.instant();
        var grip = grips.merge(
                token.token().id(),
                new Grip(token, now),
                (before, mine) -> before.isOf(token.hand()) || before.isForgottenAt(now) ? mine : before);
        return grip.isOf(token.hand());
    }

    @Override
    public Optional<Held> stillHas(Hand hand, TokenId token) {
        var now = clock.instant();
        var grip = grips.computeIfPresent(
                token,
                (id, before) ->
                        before.isOf(hand) && !before.isForgottenAt(now) ? new Grip(before.held(), now) : before);
        return Optional.ofNullable(grip)
                .filter(mine -> mine.isOf(hand) && !mine.isForgottenAt(now))
                .map(Grip::held);
    }

    @Override
    public List<Held> in(CampaignId campaign) {
        return grips.values().stream()
                .map(Grip::held)
                .filter(held -> held.map().campaign().equals(campaign))
                .toList();
    }

    @Override
    public void update(Held token) {
        grips.computeIfPresent(
                token.token().id(),
                (id, before) -> before.isOf(token.hand()) ? new Grip(token, before.last()) : before);
    }

    @Override
    public Optional<Held> holding(TokenId token) {
        var now = clock.instant();
        return Optional.ofNullable(grips.get(token))
                .filter(grip -> !grip.isForgottenAt(now))
                .map(Grip::held);
    }

    @Override
    public void letGo(TokenId token) {
        grips.remove(token);
    }

    @Override
    public List<Held> letGoOf(String device) {
        var all = grips.values().stream()
                .map(Grip::held)
                .filter(held -> held.hand().device().equals(device))
                .toList();
        all.forEach(held -> grips.remove(held.token().id()));
        return all;
    }
}
