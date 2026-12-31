package io.github.aldepe.taverna.copies.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.copies.application.CopyRounds.Setback;
import io.github.aldepe.taverna.copies.domain.Copy;
import io.github.aldepe.taverna.copies.domain.CopyProblem;
import io.github.aldepe.taverna.copies.domain.CopyReason;
import io.github.aldepe.taverna.live.WhoIsHere;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CopyRoundsTest {

    private Instant now = Instant.parse("2026-12-31T18:00:00Z");
    private String mark = "1";
    private boolean someoneIsHere;
    private boolean hasAnotherPlace = true;
    private String refuses;
    private boolean theDiskIsConnected = true;
    private final List<Copy> shelf = new ArrayList<>();
    private final List<String> asked = new ArrayList<>();

    private final CopyRounds rounds =
            new CopyRounds(Optional.of(new Maker()), new Shelf(), () -> mark, new People(), new MovingClock());

    private final class MovingClock extends Clock {

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final class People implements WhoIsHere {

        @Override
        public List<Visitor> everywhere() {
            return someoneIsHere ? List.of(new Visitor(AccountId.random(), "", Optional.empty())) : List.of();
        }
    }

    private final class Shelf implements CopyShelfPort {

        @Override
        public List<Copy> all() {
            return shelf.stream()
                    .sorted(Comparator.comparing(Copy::madeAt).reversed())
                    .toList();
        }

        @Override
        public Optional<String> otherPlace() {
            return hasAnotherPlace ? Optional.of("D:\\Taverna") : Optional.empty();
        }

        @Override
        public void forget(List<Copy> copies) {
            shelf.removeAll(copies);
        }
    }

    private final class Maker implements CopyMakerPort {

        @Override
        public String make(CopyReason reason, boolean quick) throws CopyFailedException {
            asked.add(reason + (quick ? " quickly" : ""));
            if (refuses != null) {
                throw new CopyFailedException(refuses);
            }
            shelf.add(new Copy(now.toString(), now, reason, !quick, mark, 1, List.of(), true, theDiskIsConnected));
            return theDiskIsConnected ? "" : "The disk is not connected.";
        }

        @Override
        public void sendAway() throws CopyFailedException {
            asked.add("send");
            if (!theDiskIsConnected) {
                throw new CopyFailedException("The disk is not connected.");
            }
            shelf.replaceAll(it -> new Copy(
                    it.id(), it.madeAt(), it.reason(), it.tried(), it.mark(), it.bytes(), it.campaigns(), true, true));
        }
    }

    private void after(Duration time) {
        now = now.plus(time);
        rounds.look();
    }

    @Test
    void anEveningEndsWithACopy() {
        rounds.look();
        someoneIsHere = true;
        mark = "2";
        after(Duration.ofMinutes(2));
        mark = "3";
        after(Duration.ofMinutes(60));
        mark = "4";
        someoneIsHere = false;
        after(Duration.ofMinutes(20));
        after(Duration.ofMinutes(8));
        after(Duration.ofMinutes(2));
        after(Duration.ofMinutes(30));

        assertThat(asked).containsExactly("DAY", "LONG quickly", "EVENING");
        assertThat(rounds.setback()).isEmpty();
        assertThat(rounds.isMissingOne()).isFalse();
    }

    @Test
    void afterAProblemItWaitsAnHourAndTriesAgain() {
        refuses = "Docker does not answer.";
        rounds.look();
        after(Duration.ofMinutes(59));
        assertThat(asked).containsExactly("DAY");
        assertThat(rounds.setback()).map(Setback::kind).contains(Setback.Kind.NOT_MADE);
        assertThat(rounds.setback()).map(Setback::why).contains("Docker does not answer.");
        assertThat(rounds.isMissingOne()).isTrue();

        refuses = null;
        after(Duration.ofMinutes(1));

        assertThat(asked).containsExactly("DAY", "DAY");
        assertThat(rounds.isMissingOne()).isFalse();
    }

    @Test
    void whatCouldNotBeTakenAwayGoesLater() {
        theDiskIsConnected = false;
        rounds.look();
        assertThat(rounds.setback()).map(Setback::kind).contains(Setback.Kind.NOT_AWAY);

        theDiskIsConnected = true;
        after(Duration.ofMinutes(60));

        assertThat(asked).containsExactly("DAY", "send");
        assertThat(shelf).allMatch(Copy::away);
        assertThat(rounds.isMissingOne()).isFalse();
    }

    @Test
    void withoutAnotherPlaceNothingIsMissing() {
        hasAnotherPlace = false;
        theDiskIsConnected = false;
        refuses = null;
        shelf.add(new Copy("x", now, CopyReason.DAY, true, mark, 1, List.of(), true, false));

        rounds.look();

        assertThat(asked).isEmpty();
    }

    @Test
    void onlyOneAtATime() {
        var inside = new CopyRounds(
                Optional.of(new CopyMakerPort() {
                    @Override
                    public String make(CopyReason reason, boolean quick) {
                        assertThatExceptionOfType(RefusedException.class)
                                .isThrownBy(() -> rounds2().make(CopyReason.HAND, false))
                                .extracting(RefusedException::reason)
                                .isEqualTo(CopyProblem.ALREADY_COPYING);
                        asked.add("one");
                        return "";
                    }

                    @Override
                    public void sendAway() {}
                }),
                new Shelf(),
                () -> mark,
                new People(),
                new MovingClock());
        theOther = inside;

        inside.make(CopyReason.HAND, false);

        assertThat(asked).containsExactly("one");
        assertThat(inside.isBusy()).isFalse();
    }

    private CopyRounds theOther;

    private CopyRounds rounds2() {
        return theOther;
    }

    @Test
    void withoutTheScriptsThereAreNone() {
        var without = new CopyRounds(Optional.empty(), new Shelf(), () -> mark, new People(), new MovingClock());

        without.look();

        assertThat(without.arePossible()).isFalse();
        assertThat(without.isMissingOne()).isFalse();
        assertThatExceptionOfType(RefusedException.class).isThrownBy(() -> without.make(CopyReason.HAND, false));
    }
}
