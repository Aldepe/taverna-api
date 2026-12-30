package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.catalogue.Catalogue;
import io.github.aldepe.taverna.dice.QuietDice;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.RequestChanged;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.RequestGone;
import io.github.aldepe.taverna.heroes.domain.HeroProblem;
import io.github.aldepe.taverna.heroes.domain.Request;
import io.github.aldepe.taverna.heroes.domain.Request.Asked;
import io.github.aldepe.taverna.heroes.domain.Request.Damage;
import io.github.aldepe.taverna.heroes.domain.Request.Result;
import io.github.aldepe.taverna.heroes.domain.SeenRequest;
import io.github.aldepe.taverna.heroes.domain.Toss;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.Figures;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The DM asks several to roll for the same thing, and sees all the results together. The players get a note with what they
 * have to do, and for everybody else the dice are thrown at once, without anybody seeing them.
 */
@UseCase
public class AskForRolls {

    private static final int TWENTY = 20;
    private static final int MOST_OPEN = 20;

    private final HeroDesk desk;
    private final Figures figures;
    private final Catalogue catalogue;
    private final QuietDice dice;
    private final RequestRepositoryPort requests;
    private final HeroEventsPort events;
    private final Clock clock;

    AskForRolls(
            HeroDesk desk,
            Figures figures,
            Catalogue catalogue,
            QuietDice dice,
            RequestRepositoryPort requests,
            HeroEventsPort events,
            Clock clock) {
        this.desk = desk;
        this.figures = figures;
        this.catalogue = catalogue;
        this.dice = dice;
        this.requests = requests;
        this.events = events;
        this.clock = clock;
    }

    /** Some are characters, who do not need to be on a map, and the others are tokens of the one that is open. */
    public record Question(
            UUID id,
            RollKind kind,
            String key,
            String label,
            Optional<Integer> difficulty,
            boolean blind,
            Optional<Damage> damage,
            List<CreatureId> characters,
            List<TokenId> tokens) {}

    public void ask(CampaignId campaign, AccountId who, Question what) {
        var turn = desk.turnOfDm(campaign, who);
        if (requests.find(campaign, what.id()).isPresent()) {
            return;
        }
        Toss.mustExist(what.kind(), what.key());
        var asked = new ArrayList<Asked>();
        for (var token : what.tokens()) {
            var target = figures.target(campaign, who, token);
            asked.add(
                    ask(turn, campaign, what, target.creature(), Optional.of(token), target.name(), target.monster()));
        }
        for (var character : what.characters()) {
            if (asked.stream().noneMatch(it -> it.creature().equals(character))) {
                var figure = figures.find(campaign, character)
                        .orElseThrow(() -> new RefusedException(HeroProblem.HERO_NOT_FOUND));
                asked.add(ask(
                        turn,
                        campaign,
                        what,
                        character,
                        Optional.empty(),
                        figure.look().name(),
                        Optional.empty()));
            }
        }
        var request = new Request(
                what.id(),
                campaign,
                what.kind(),
                what.key(),
                what.label(),
                what.difficulty(),
                what.blind(),
                what.damage(),
                asked,
                clock.instant());
        makeRoom(campaign);
        requests.save(request);
        events.publish(new RequestChanged(Optional.empty(), request));
    }

    /** The oldest ones that nobody has closed. */
    private void makeRoom(CampaignId campaign) {
        requests.in(campaign).stream().skip(MOST_OPEN - 1).forEach(old -> {
            requests.delete(old.id());
            events.publish(new RequestGone(old));
        });
    }

    private Asked ask(
            HeroDesk.Turn turn,
            CampaignId campaign,
            Question what,
            CreatureId creature,
            Optional<TokenId> token,
            String name,
            Optional<EntryId> monster) {
        var figure = figures.find(campaign, creature);
        var hasSheet = figure.filter(Figures.Figure::hasSheet).isPresent();
        var owner = figure.flatMap(Figures.Figure::owner);
        if (hasSheet && owner.isPresent()) {
            // It is for its player.
            return new Asked(creature, token, owner, name, Optional.empty());
        }
        var bonus = hasSheet
                ? bonusOf(turn, creature, what)
                : monster.map(it -> bonusOf(it, turn.viewer().account(), what)).orElse(0);
        var natural = dice.roll(TWENTY);
        return new Asked(
                creature,
                token,
                Optional.empty(),
                name,
                Optional.of(new Result(Optional.empty(), natural + bonus, natural)));
    }

    private static int bonusOf(HeroDesk.Turn turn, CreatureId hero, Question what) {
        return Toss.check(turn.open(hero).sheet(), what.kind(), what.key(), Edge.NONE, 0)
                .dice()
                .getFirst()
                .formula()
                .bonus();
    }

    private int bonusOf(EntryId monster, AccountId dm, Question what) {
        var fighter = catalogue.fighter(monster, dm);
        return switch (what.kind()) {
            case SAVE -> fighter.saves().getOrDefault(Ability.valueOf(what.key()), 0);
            case SKILL -> {
                var skill = Skill.valueOf(what.key());
                yield fighter.skills().getOrDefault(skill, fighter.modifiers().getOrDefault(skill.ability(), 0));
            }
            default -> fighter.modifiers().getOrDefault(Ability.valueOf(what.key()), 0);
        };
    }

    /** For the DM all of them, and for a player the ones that are for their characters. */
    public List<SeenRequest> open(CampaignId campaign, AccountId who) {
        var viewer = desk.member(campaign, who);
        return requests.in(campaign).stream()
                .map(request -> request.seenBy(viewer))
                .flatMap(Optional::stream)
                .toList();
    }

    /** Whoever has not answered does not have to any more. */
    public void close(CampaignId campaign, AccountId who, UUID id) {
        desk.turnOfDm(campaign, who);
        requests.find(campaign, id).ifPresent(request -> {
            requests.delete(id);
            events.publish(new RequestGone(request));
        });
    }
}
