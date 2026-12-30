package io.github.aldepe.taverna.encounters.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Who the characters are going to fight against. The story keeps its page, with its name, its notes and its map: the one
 * here is the one where the enemies have their spots. In their own lair, some monsters can do more. It remembers when it
 * went to the table for the last time, so that nobody puts everybody twice without noticing.
 */
public record Encounter(
        PageId page,
        CampaignId campaign,
        Party party,
        boolean inLair,
        Optional<MapId> map,
        List<Enemy> enemies,
        Optional<Instant> begunAt) {

    static final int MOST_KINDS = 30;
    static final int MOST_ENEMIES = 100;

    public Encounter {
        Objects.requireNonNull(page, "page");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(party, "party");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(begunAt, "begunAt");
        enemies = List.copyOf(enemies);
        if (enemies.size() > MOST_KINDS
                || enemies.stream().mapToInt(Enemy::count).sum() > MOST_ENEMIES) {
            throw new RefusedException(EncounterProblem.TOO_MANY_ENEMIES);
        }
    }

    public static Encounter empty(PageId page, CampaignId campaign, Party party) {
        return new Encounter(page, campaign, party, false, Optional.empty(), List.of(), Optional.empty());
    }

    public Encounter forParty(Party newParty) {
        return new Encounter(page, campaign, newParty, inLair, map, enemies, begunAt);
    }

    public Encounter inLair(boolean now) {
        return new Encounter(page, campaign, party, now, map, enemies, begunAt);
    }

    public Encounter begun(Instant now) {
        return new Encounter(page, campaign, party, inLair, map, enemies, Optional.of(now));
    }

    /** At the end. Somebody who was already there stays as they are, because asking twice is only an accident. */
    public Encounter with(Enemy enemy) {
        if (enemies.stream().anyMatch(each -> each.id().equals(enemy.id()))) {
            return this;
        }
        var more = new ArrayList<>(enemies);
        more.add(enemy);
        return withEnemies(more);
    }

    public Enemy enemy(EnemyId id) {
        return enemies.stream()
                .filter(each -> each.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new RefusedException(EncounterProblem.ENEMY_NOT_FOUND));
    }

    public Encounter changing(EnemyId id, UnaryOperator<Enemy> how) {
        var changed = how.apply(enemy(id));
        return withEnemies(enemies.stream()
                .map(each -> each.id().equals(id) ? changed : each)
                .toList());
    }

    public Encounter without(EnemyId id) {
        return withEnemies(
                enemies.stream().filter(each -> !each.id().equals(id)).toList());
    }

    /** The one of its page. On another map, the spots of before do not mean anything. */
    public Encounter on(Optional<MapId> now) {
        if (now.equals(map)) {
            return this;
        }
        var nowhere = enemies.stream().map(each -> each.waitingAt(List.of())).toList();
        return new Encounter(page, campaign, party, inLair, now, nowhere, begunAt);
    }

    private Encounter withEnemies(List<Enemy> newEnemies) {
        return new Encounter(page, campaign, party, inLair, map, newEnemies, begunAt);
    }
}
