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
import io.github.aldepe.taverna.tabletop.domain.Bond;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Fighter;
import io.github.aldepe.taverna.tabletop.domain.Health;
import io.github.aldepe.taverna.tabletop.domain.Look;
import io.github.aldepe.taverna.tabletop.domain.Nature;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.Stats;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
    public void write(CampaignId campaign, AccountId who, CreatureId id, Optional<AccountId> owner, Update update) {
        var turn = desk.turnOf(campaign, who);
        var look = Portraits.toLook(update.look(), owner);
        looks.check(campaign, look);
        var numbers = update.numbers();
        var before = creatures.find(id);
        if (before.isEmpty()) {
            pieces.add(
                    turn,
                    begun(
                            id,
                            campaign,
                            look,
                            numbers.hitPoints(),
                            Portraits.toStats(numbers),
                            Optional.empty(),
                            Bond.SHEET));
            return;
        }
        var creature = before.filter(it -> it.campaign().equals(campaign) && it.isCharacter())
                .orElseThrow(() -> new RefusedException(TabletopProblem.CHARACTER_NOT_FOUND));
        pieces.saveWithoutTheSheet(
                turn,
                creature,
                creature.outOfItsSheet(look, numbers.hitPoints(), Portraits.toStats(numbers)),
                Optional.empty());
    }

    private static Creature begun(
            CreatureId id,
            CampaignId campaign,
            Look look,
            int hitPoints,
            Stats stats,
            Optional<Nature> nature,
            Bond bond) {
        return new Creature(
                id,
                campaign,
                look,
                Optional.of(Health.full(hitPoints)),
                stats,
                List.of(),
                Optional.empty(),
                "",
                Optional.empty(),
                nature,
                bond,
                0);
    }

    @Override
    public void bring(CampaignId campaign, AccountId who, CreatureId beside, CreatureId id, Companion it) {
        var turn = desk.turnOf(campaign, who);
        if (creatures.find(id).isPresent()) {
            return;
        }
        var character = character(campaign, beside)
                .orElseThrow(() -> new RefusedException(TabletopProblem.CHARACTER_NOT_FOUND));
        var companion = begun(
                id,
                campaign,
                new Look(
                        it.name(),
                        Optional.empty(),
                        Optional.of(it.emblem()),
                        it.size(),
                        character.look().owner()),
                it.hitPoints(),
                new Stats(Optional.of(it.armorClass()), it.initiative(), it.speed(), it.darkvision()),
                Optional.of(Nature.of(it.monster(), it.powers())),
                Bond.COMPANION);
        pieces.add(turn, companion);
        turn.table()
                .map()
                .ifPresent(map -> tokens.of(beside).stream()
                        .filter(token -> token.map().equals(map))
                        .findFirst()
                        .ifPresent(token -> putNextTo(turn, token, companion)));
    }

    /** Hidden if the character is, because it would give them away. */
    private void putNextTo(Desk.Turn turn, Token character, Creature companion) {
        var map = turn.mapOf(character);
        var squares = (character.creature().look().size() + companion.look().size()) / 2;
        var at = new Point(
                character.at().x() + squares * map.map().grid().size(),
                character.at().y());
        pieces.put(
                turn,
                map,
                new Token(
                        new TokenId(UUID.randomUUID()),
                        map.id(),
                        companion,
                        map.map().inside(at),
                        0,
                        character.hidden(),
                        0));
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
                        token.creature().stats().armorClass(),
                        token.creature().nature().filter(nature -> viewer.dm()).map(Nature::monster)))
                .orElseThrow(() -> new RefusedException(TabletopProblem.TOKEN_NOT_FOUND));
    }

    /** A player only reaches the map that is on the table. */
    private boolean canReach(CampaignId campaign, MapId map, Viewer viewer) {
        return desk.open(campaign, map, viewer).visibleTo(viewer);
    }
}
