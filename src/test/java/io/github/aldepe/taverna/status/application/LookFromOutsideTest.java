package io.github.aldepe.taverna.status.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.status.domain.Outside;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class LookFromOutsideTest {

    private Instant now = Instant.parse("2026-12-31T18:00:00Z");
    private final InstantSource source = () -> now;
    private final Clock clock = source.withZone(ZoneOffset.UTC);
    private final Door door = new Door();
    private final LookFromOutside look = new LookFromOutside(door, clock);

    /** The one to the Internet, which here is open or closed when the test says so. */
    private class Door implements OutsidePort {

        private boolean isOpen = true;
        private int tries;
        private Outside last;

        @Override
        public void tryIt() {
            tries++;
            last = new Outside(clock.instant(), isOpen ? OptionalInt.of(90) : OptionalInt.empty());
        }

        @Override
        public Optional<Outside> last() {
            return Optional.ofNullable(last);
        }
    }

    private void pass(int minutes) {
        for (var i = 0; i < minutes; i++) {
            now = now.plus(Duration.ofMinutes(1));
            look.execute();
        }
    }

    @Test
    void whenAllIsWellItIsEnoughFromTimeToTime() {
        pass(21);

        assertThat(door.tries).isEqualTo(3);
    }

    /** Otherwise whoever looks after Taverna would see a trouble for ten minutes each time that they open it. */
    @Test
    void whenNobodyCanComeInItIsTriedAgainAtOnce() {
        door.isOpen = false;
        pass(2);
        door.isOpen = true;
        pass(1);

        assertThat(door.last().orElseThrow().isOpen()).isTrue();
        assertThat(door.tries).isEqualTo(3);
    }
}
