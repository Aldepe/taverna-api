package io.github.aldepe.taverna.tabletop.infrastructure.live;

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
                (before, mine) ->
                        before.held().hand().equals(token.hand()) || before.isForgottenAt(now) ? mine : before);
        return grip.held().hand().equals(token.hand());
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
