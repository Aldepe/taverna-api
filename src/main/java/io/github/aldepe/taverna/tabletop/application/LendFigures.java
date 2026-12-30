package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.tabletop.Figures;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Fighter;
import io.github.aldepe.taverna.tabletop.domain.Health;
import io.github.aldepe.taverna.tabletop.domain.Look;
import io.github.aldepe.taverna.tabletop.domain.Stats;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/** What the sheets can do with their figures. */
@UseCase
public class LendFigures implements Figures {

    private final Desk desk;
    private final Looks looks;
    private final Pieces pieces;
    private final CreatureRepositoryPort creatures;
    private final TokenRepositoryPort tokens;
    private final CombatRepositoryPort combats;

    LendFigures(
            Desk desk,
            Looks looks,
            Pieces pieces,
            CreatureRepositoryPort creatures,
            TokenRepositoryPort tokens,
            CombatRepositoryPort combats) {
        this.desk = desk;
        this.looks = looks;
        this.pieces = pieces;
        this.creatures = creatures;
        this.tokens = tokens;
        this.combats = combats;
    }

    @Override
    public void hold(CampaignId campaign) {
        desk.hold(campaign);
    }

    @Override
    public List<Figure> in(CampaignId campaign) {
        return creatures.charactersIn(campaign).stream().map(Portraits::of).toList();
    }

    @Override
    public Optional<Figure> find(CampaignId campaign, CreatureId id) {
        return character(campaign, id).map(Portraits::of);
    }

    private Optional<Creature> character(CampaignId campaign, CreatureId id) {
        return creatures.find(id).filter(it -> it.campaign().equals(campaign) && it.isCharacter());
    }

    @Override
    public void write(
            CampaignId campaign,
            AccountId who,
            CreatureId id,
            Appearance look,
            Optional<AccountId> owner,
            Numbers numbers) {
        var turn = desk.turnOf(campaign, who);
        var newLook = new Look(look.name(), look.image(), look.emblem(), look.size(), owner);
        looks.check(campaign, newLook);
        var stats = new Stats(Optional.of(numbers.armorClass()), numbers.initiative(), numbers.speed());
        var before = creatures.find(id);
        if (before.isEmpty()) {
            pieces.add(turn, begun(campaign, id, newLook, numbers.hitPoints(), stats));
            return;
        }
        var creature = before.filter(it -> it.campaign().equals(campaign) && it.isCharacter())
                .orElseThrow(() -> new RefusedException(TabletopProblem.CHARACTER_NOT_FOUND));
        pieces.saveWithoutTheSheet(
                turn, creature, creature.outOfItsSheet(newLook, numbers.hitPoints(), stats), Optional.empty());
    }

    private static Creature begun(CampaignId campaign, CreatureId id, Look look, int hitPoints, Stats stats) {
        return new Creature(
                id,
                campaign,
                look,
                Optional.of(Health.full(hitPoints)),
                stats,
                List.of(),
                "",
                Optional.empty(),
                Optional.empty(),
                true,
                0);
    }

    @Override
    public void restore(CampaignId campaign, AccountId who, CreatureId id) {
        change(campaign, who, id, Creature::rested);
    }

    @Override
    public void heal(CampaignId campaign, AccountId who, CreatureId id, int points) {
        change(campaign, who, id, creature -> creature.healed(points));
    }

    @Override
    public void protect(CampaignId campaign, AccountId who, CreatureId id, int points) {
        change(campaign, who, id, creature -> creature.protectedBy(points));
    }

    private void change(CampaignId campaign, AccountId who, CreatureId id, UnaryOperator<Creature> how) {
        var turn = desk.turnOf(campaign, who);
        character(campaign, id)
                .ifPresent(
                        creature -> pieces.saveWithoutTheSheet(turn, creature, how.apply(creature), Optional.empty()));
    }

    @Override
    public void beginAt(CampaignId campaign, AccountId who, CreatureId id, int initiative) {
        var turn = desk.turnOf(campaign, who);
        turn.table().map().ifPresent(onTable -> {
            var map = turn.open(onTable);
            combats.on(onTable)
                    .ifPresent(combat -> combat.fighters().stream()
                            .filter(isWaiting(id))
                            .findFirst()
                            .ifPresent(fighter -> pieces.save(
                                    turn,
                                    map,
                                    Optional.of(combat),
                                    Optional.of(combat.withInitiative(
                                            fighter.token().id(), initiative)))));
        });
    }

    private static Predicate<Fighter> isWaiting(CreatureId id) {
        return fighter -> fighter.token().creature().id().equals(id)
                && fighter.initiative().isEmpty();
    }

    @Override
    public void remove(CampaignId campaign, AccountId who, CreatureId id) {
        var turn = desk.turnOf(campaign, who);
        character(campaign, id).ifPresent(character -> pieces.delete(turn, character));
    }

    @Override
    public Target target(CampaignId campaign, AccountId who, TokenId id) {
        var viewer = desk.member(campaign, who);
        return tokens.find(id)
                .filter(token -> token.creature().campaign().equals(campaign) && token.visibleTo(viewer))
                .filter(token -> canReach(campaign, token.map(), viewer))
                .map(token -> new Target(
                        id,
                        token.creature().id(),
                        token.creature().look().name(),
                        token.creature().stats().armorClass()))
                .orElseThrow(() -> new RefusedException(TabletopProblem.TOKEN_NOT_FOUND));
    }

    /** A player only reaches the map that is on the table. */
    private boolean canReach(CampaignId campaign, MapId map, Viewer viewer) {
        return desk.open(campaign, map, viewer).visibleTo(viewer);
    }
}
