package io.github.aldepe.taverna.tabletop.infrastructure.live;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Hand;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Held;
import io.github.aldepe.taverna.tabletop.domain.BattleMap;
import io.github.aldepe.taverna.tabletop.domain.Grid;
import io.github.aldepe.taverna.tabletop.domain.GridKind;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import io.github.aldepe.taverna.tabletop.domain.Viewer;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class MemoryHandsTest {

    private static final Hand JON = new Hand(AccountId.random(), "the laptop");
    private static final Hand LUCIA = new Hand(AccountId.random(), "the tablet");

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.EPOCH);
    private final MemoryHands hands = new MemoryHands(((InstantSource) now::get).withZone(ZoneOffset.UTC));
    private final OpenMap map = new OpenMap(
            BattleMap.createdAt(
                    Instant.EPOCH,
                    CampaignId.random(),
                    "La costa",
                    ImageId.random(),
                    100,
                    100,
                    new Grid(GridKind.SQUARE, 10, new Point(0, 0), true, 5)),
            true);
    private final Token token = token();

    @Test
    void whoeverIsFirstHasItUntilTheyLetGo() {
        assertThat(hands.take(held(token, JON))).isTrue();
        assertThat(hands.take(held(token, LUCIA))).isFalse();
        assertThat(hands.take(held(token, JON))).isTrue();

        hands.letGo(token.id());

        assertThat(hands.take(held(token, LUCIA))).isTrue();
    }

    @Test
    void aHandThatIsForgottenOpensByItself() {
        hands.take(held(token, JON));
        wait(MemoryHands.FORGOTTEN.minusSeconds(1));
        // Carrying it is saying that one still has it.
        assertThat(hands.stillHas(JON, token.id())).isPresent();
        assertThat(hands.stillHas(LUCIA, token.id())).isEmpty();
        wait(MemoryHands.FORGOTTEN.minusSeconds(1));
        assertThat(hands.take(held(token, LUCIA))).isFalse();

        wait(Duration.ofSeconds(2));
        assertThat(hands.holding(token.id())).isEmpty();
        assertThat(hands.stillHas(JON, token.id())).isEmpty();
        assertThat(hands.take(held(token, LUCIA))).isTrue();
    }

    @Test
    void whatChangesAboutATokenIsRememberedByTheHandThatHasIt() {
        hands.take(held(token, JON));
        var moved = token.movedTo(new Point(5, 5));

        hands.update(held(moved, LUCIA));
        assertThat(hands.stillHas(JON, token.id())).map(Held::token).contains(token);
        hands.update(held(moved, JON));
        assertThat(hands.stillHas(JON, token.id())).map(Held::token).contains(moved);
        assertThat(hands.in(map.campaign())).hasSize(1);

        // Whoever has let go does not get it back.
        hands.letGo(token.id());
        hands.update(held(moved, JON));
        assertThat(hands.holding(token.id())).isEmpty();
    }

    @Test
    void aDeviceThatGoesOnlyLetsGoOfItsOwn() {
        var other = token();
        hands.take(held(token, JON));
        hands.take(held(other, LUCIA));

        assertThat(hands.letGoOf(JON.device())).extracting(Held::token).containsExactly(token);

        assertThat(hands.holding(token.id())).isEmpty();
        assertThat(hands.holding(other.id())).isPresent();
    }

    private void wait(Duration time) {
        now.updateAndGet(before -> before.plus(time));
    }

    private Held held(Token which, Hand hand) {
        return new Held(map, which, hand, new Viewer(hand.account(), false));
    }

    private static Token token() {
        return new Token(
                new TokenId(UUID.randomUUID()),
                new MapId(UUID.randomUUID()),
                "Trasgo",
                Optional.empty(),
                new Point(1, 1),
                1,
                0,
                Optional.empty(),
                false,
                0);
    }
}
