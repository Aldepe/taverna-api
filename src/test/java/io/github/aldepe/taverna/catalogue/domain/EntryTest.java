package io.github.aldepe.taverna.catalogue.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.rulebook.Subclass;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EntryTest {

    private static final AccountId NEREA = AccountId.random();
    private static final Reader DM = new Reader(NEREA, true);
    private static final Reader PLAYER = new Reader(NEREA, false);
    private static final Monster GOBLIN = Monsters.with(Map.of());
    private static final Rule FALLING = new Rule(RuleFamily.DANGER, "peligro", "Al caer desde una gran altura…");

    private static Published from(EntrySource source, String id) {
        return new Published(
                SourceId.of(source),
                id,
                Set.of(id),
                "2024",
                "5.2.1",
                EntryLanguage.SPANISH,
                "CC-BY-4.0",
                Optional.empty(),
                Instant.EPOCH);
    }

    @Test
    void thePlayersDoNotSeeTheMonsters() {
        var goblin = Entry.published("Goblin", "Goblin", from(EntrySource.SRD, "goblin"), GOBLIN);
        var falling = Entry.published("Caídas", "", from(EntrySource.SRD, "caidas"), FALLING);

        assertThat(goblin.visibleTo(DM)).isTrue();
        assertThat(goblin.visibleTo(PLAYER)).isFalse();
        assertThat(falling.visibleTo(PLAYER)).isTrue();
    }

    @Test
    void aMonsterThatSomebodyHasWrittenIsOnlyForThem() {
        var mine = Entry.own(new EntryId(UUID.randomUUID()), "Goblin tuerto", NEREA, Optional.empty(), GOBLIN);

        assertThat(mine.visibleTo(DM)).isTrue();
        assertThat(mine.visibleTo(PLAYER)).isFalse();
        assertThat(mine.visibleTo(new Reader(AccountId.random(), true))).isFalse();
    }

    @Test
    void whatADmWritesForTheCharactersIsForTheirPlayersToo() {
        var oath = new HeroSheet(new Subclass(new EntryId(UUID.randomUUID()), "Juran…", Optional.empty(), List.of()));
        var mine = Entry.own(new EntryId(UUID.randomUUID()), "Juramento del faro", NEREA, Optional.empty(), oath);

        assertThat(mine.visibleTo(DM)).isTrue();
        assertThat(mine.visibleTo(PLAYER)).isTrue();
        // In the campaign of somebody else there is no such thing, also for its author.
        assertThat(mine.visibleTo(new Reader(AccountId.random(), false))).isFalse();
    }

    @Test
    void aMonsterDoesNotTurnIntoSomethingElse() {
        var mine = Entry.own(new EntryId(UUID.randomUUID()), "Goblin tuerto", NEREA, Optional.empty(), GOBLIN);

        assertThatThrownBy(() -> mine.written("Caídas", FALLING)).isInstanceOf(RefusedException.class);
    }

    @Test
    void theSameEntryHasTheSameIdInEveryInstallation() {
        var id = from(EntrySource.SRD, "goblin").idFor(EntryKind.MONSTER);

        assertThat(id).isEqualTo(new EntryId(UUID.fromString("4ae809b2-c735-3bb3-9c64-9dd9b7c0c9d9")));
        assertThat(id)
                .isNotEqualTo(from(EntrySource.SRD, "goblin").idFor(EntryKind.SPELL))
                .isNotEqualTo(from(EntrySource.PUBLIC_API, "goblin").idFor(EntryKind.MONSTER));
    }

    @Test
    void whatIsPublishedIsNotWrittenAgain() {
        var goblin = Entry.published("Goblin", "Goblin", from(EntrySource.SRD, "goblin"), GOBLIN);

        assertThatThrownBy(() -> goblin.written("Otro", GOBLIN)).isInstanceOf(RefusedException.class);
        assertThatThrownBy(() -> goblin.withFace(Optional.empty())).isInstanceOf(RefusedException.class);
    }

    @Test
    void eachTimeThatItIsWrittenItIsAnotherVersion() {
        var mine = Entry.own(new EntryId(UUID.randomUUID()), "Goblin tuerto", NEREA, Optional.empty(), GOBLIN);
        var again = mine.written("Goblin ciego", GOBLIN);

        assertThat(again.name()).isEqualTo("Goblin ciego");
        assertThat(again.mustBeOwn().version()).isEqualTo(1);
        assertThat(again.withFace(Optional.empty()).mustBeOwn().version()).isEqualTo(1);
    }

    @Test
    void theNameOfAnOwnMonsterFitsUnderAMedal() {
        assertThatThrownBy(() ->
                        Entry.own(new EntryId(UUID.randomUUID()), "x".repeat(37), NEREA, Optional.empty(), GOBLIN))
                .isInstanceOf(RefusedException.class);
        assertThat(Entry.own(new EntryId(UUID.randomUUID()), "x".repeat(37), NEREA, Optional.empty(), FALLING)
                        .name())
                .hasSize(37);
    }
}
