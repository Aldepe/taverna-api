package io.github.aldepe.taverna.encounters.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EncounterTest {

    private static final EntryId GOBLIN = new EntryId(UUID.randomUUID());
    private static final MapId PIER = new MapId(UUID.randomUUID());

    private final Encounter empty = Encounter.empty(new PageId(UUID.randomUUID()), CampaignId.random(), new Party(4, 3))
            .on(Optional.of(PIER));
    private final Enemy goblins = enemy("Goblin").changed("Goblin", 3, Optional.empty(), Optional.empty());

    private static Enemy enemy(String name) {
        return Enemy.one(new EnemyId(UUID.randomUUID()), GOBLIN, Optional.empty(), name);
    }

    private static void refused(ThrowingCallable action, EncounterProblem reason) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(
                        RefusedException.class,
                        refused -> assertThat(refused.reason()).isEqualTo(reason));
    }

    @Test
    void addingTheSameOneTwiceIsOnlyAnAccident() {
        var once = empty.with(goblins);

        assertThat(once.with(goblins.changed("Otro", 1, Optional.empty(), Optional.empty())))
                .isEqualTo(once);
        assertThat(once.with(enemy("Goblin")).enemies()).hasSize(2);
    }

    @Test
    void aNameThatIsTooLongIsCutToFitUnderAMedal() {
        var enemy = enemy("La mismísima baronesa Elvira de los Acantilados Rotos");

        assertThat(enemy.name()).hasSize(Enemy.MAX_NAME_LENGTH).endsWith("…").startsWith("La mismísima");
    }

    @Test
    void withFewerOfThemTheLastSpotsAreForgotten() {
        var spots = List.of(new Spot(1, 1), new Spot(2, 2), new Spot(3, 3));
        var waiting = goblins.waitingAt(spots);
        assertThat(waiting.spots()).hasSize(3);

        assertThat(waiting.changed("Goblin", 2, Optional.empty(), Optional.empty())
                        .spots())
                .containsExactly(new Spot(1, 1), new Spot(2, 2));
        assertThat(goblins.waitingAt(IntStream.range(0, 9)
                                .mapToObj(i -> new Spot(i, i))
                                .toList())
                        .spots())
                .hasSize(3);
    }

    @Test
    void onAnotherMapNobodyHasASpot() {
        var placed = empty.with(goblins).changing(goblins.id(), enemy -> enemy.waitingAt(List.of(new Spot(5, 5))));

        assertThat(placed.on(Optional.of(PIER))).isEqualTo(placed);
        assertThat(placed.on(Optional.of(new MapId(UUID.randomUUID())))
                        .enemies()
                        .getFirst()
                        .spots())
                .isEmpty();
        assertThat(placed.on(Optional.empty()).enemies().getFirst().spots()).isEmpty();
    }

    @Test
    void theOthersStayAsTheyWere() {
        var boss = enemy("Jefe goblin");
        var both = empty.with(goblins).with(boss);

        assertThat(both.changing(boss.id(), it -> it.changed("Rey goblin", 1, Optional.of(40), Optional.of(17)))
                        .enemies())
                .extracting(Enemy::name)
                .containsExactly("Goblin", "Rey goblin");
        assertThat(both.without(goblins.id()).enemies()).containsExactly(boss);
        refused(() -> empty.changing(boss.id(), it -> it), EncounterProblem.ENEMY_NOT_FOUND);
    }

    @ParameterizedTest
    @CsvSource({"0,,", "41,,", "1,0,", "1,10000,", "1,,-1", "1,,100"})
    void theNumbersHaveToMakeSense(int count, Integer hitPoints, Integer armorClass) {
        refused(
                () -> goblins.changed("Goblin", count, Optional.ofNullable(hitPoints), Optional.ofNullable(armorClass)),
                EncounterProblem.ENEMY_NOT_VALID);
    }

    @Test
    void anArmyDoesNotFit() {
        var forty = goblins.changed("Goblin", 40, Optional.empty(), Optional.empty());
        var many = empty.with(forty).with(enemy("Orco").changed("Orco", 40, Optional.empty(), Optional.empty()));

        refused(
                () -> many.with(enemy("Ogro").changed("Ogro", 21, Optional.empty(), Optional.empty())),
                EncounterProblem.TOO_MANY_ENEMIES);
        assertThat(many.with(enemy("Ogro").changed("Ogro", 20, Optional.empty(), Optional.empty()))
                        .enemies())
                .hasSize(3);
    }

    @ParameterizedTest
    @CsvSource({"0,1", "13,1", "4,0", "4,21"})
    void aPartyIsSomebodyWithALevel(int characters, int level) {
        refused(() -> new Party(characters, level), EncounterProblem.PARTY_NOT_VALID);
    }

    @Test
    void withoutPlayersItIsForOne() {
        assertThat(Party.of(0)).isEqualTo(new Party(1, 1));
        assertThat(Party.of(5)).isEqualTo(new Party(5, 1));
    }
}
