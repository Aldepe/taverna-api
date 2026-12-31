package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.Battlefield;
import io.github.aldepe.taverna.tabletop.domain.Bond;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Health;
import io.github.aldepe.taverna.tabletop.domain.Look;
import io.github.aldepe.taverna.tabletop.domain.Nature;
import io.github.aldepe.taverna.tabletop.domain.Numbered;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.Stats;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puts on a map the ones who come with their numbers from the catalogue. */
@UseCase
public class BringNewcomers implements Battlefield {

    private final Desk desk;
    private final Looks looks;
    private final Pieces pieces;
    private final TokenRepositoryPort tokens;
    private final CreatureRepositoryPort creatures;

    BringNewcomers(
            Desk desk, Looks looks, Pieces pieces, TokenRepositoryPort tokens, CreatureRepositoryPort creatures) {
        this.desk = desk;
        this.looks = looks;
        this.pieces = pieces;
        this.tokens = tokens;
        this.creatures = creatures;
    }

    @Override
    public void put(CampaignId campaign, MapId id, AccountId dm, List<Newcomer> newcomers, boolean hidden) {
        var turn = desk.turnOfDm(campaign, dm);
        var map = turn.open(id);
        var before = tokens.on(id);
        var arriving = newcomers.stream()
                .filter(each -> tokens.find(new TokenId(each.token())).isEmpty())
                .toList();
        if (before.size() + arriving.size() > PutToken.MAX_TOKENS
                || creatures.count(campaign) + arriving.size() > PutToken.MAX_CREATURES) {
            throw new RefusedException(TabletopProblem.TOO_MANY_THINGS);
        }
        var names = new Numbered(
                before.stream().map(token -> token.creature().look()).toList(),
                arriving.stream().map(Newcomer::name).toList());
        for (var each : arriving) {
            var creature = toCreature(campaign, each, names.next(each.name()));
            looks.check(campaign, creature.look());
            creatures.add(creature);
            var place = map.map().inside(new Point(each.x(), each.y()));
            pieces.put(turn, map, new Token(new TokenId(each.token()), id, creature, place, 0, hidden, 0));
        }
    }

    private static Creature toCreature(CampaignId campaign, Newcomer it, String name) {
        return new Creature(
                new CreatureId(UUID.randomUUID()),
                campaign,
                new Look(name, it.image(), Optional.of(it.emblem()), it.size(), Optional.empty()),
                Optional.of(Health.full(it.hitPoints())),
                new Stats(Optional.of(it.armorClass()), it.initiative(), it.speed()),
                List.of(),
                Optional.empty(),
                "",
                Optional.empty(),
                Optional.of(Nature.of(it.monster(), it.powers())),
                Bond.NONE,
                0);
    }
}
