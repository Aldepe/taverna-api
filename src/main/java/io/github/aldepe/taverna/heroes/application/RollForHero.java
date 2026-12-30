package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.dice.DiceTray.Thrown;
import io.github.aldepe.taverna.heroes.application.HeroDesk.Open;
import io.github.aldepe.taverna.heroes.application.HeroDice.How;
import io.github.aldepe.taverna.heroes.domain.DeathSaves;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.RequestChanged;
import io.github.aldepe.taverna.heroes.domain.HeroProblem;
import io.github.aldepe.taverna.heroes.domain.Request.Result;
import io.github.aldepe.taverna.heroes.domain.Toss;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.Figures;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Everything that a character can roll, with the numbers of their sheet. Whoever asks only says what for: no number comes
 * from outside, except what somebody adds to one roll in front of everybody.
 */
@UseCase
public class RollForHero {

    static final int BIGGEST_BONUS = 100;

    private final HeroDesk desk;
    private final HeroDice dice;
    private final Figures figures;
    private final RequestRepositoryPort requests;
    private final HeroEventsPort events;

    RollForHero(HeroDesk desk, HeroDice dice, Figures figures, RequestRepositoryPort requests, HeroEventsPort events) {
        this.desk = desk;
        this.dice = dice;
        this.figures = figures;
        this.requests = requests;
        this.events = events;
    }

    /**
     * The key says which ability, which weapon, which spell or which feature. The slot is the one that has already paid
     * for the spell.
     */
    public record Wish(
            RollId id,
            RollKind kind,
            String key,
            Edge edge,
            int bonus,
            Optional<TokenId> target,
            boolean critical,
            boolean twoHands,
            List<String> extras,
            int slot,
            List<Integer> byHand,
            boolean secret) {

        public Wish {
            extras = List.copyOf(extras);
            byHand = List.copyOf(byHand);
            bonus = Math.clamp(bonus, -BIGGEST_BONUS, BIGGEST_BONUS);
        }
    }

    public void execute(CampaignId campaign, AccountId who, CreatureId id, Wish wish) {
        var turn = desk.turnOf(campaign, who);
        var hero = turn.open(id);
        if (wish.secret() && !turn.viewer().dm()) {
            throw new RefusedException(HeroProblem.CANNOT_ROLL_THAT);
        }
        if (wish.kind() == RollKind.HIT_DIE) {
            mustHaveLeft(sidesOf(wish), hero);
        }
        if (wish.kind() == RollKind.EFFECT) {
            mustHaveLeft(wish.key(), hero);
        }
        var how = new How(
                wish.id(),
                wish.secret() ? Secrecy.ONLY_DM : Secrecy.EVERYBODY,
                wish.byHand(),
                wish.target(),
                Optional.empty());
        var thrown = dice.roll(campaign, turn.viewer(), hero, tossOf(hero, wish), how);
        if (!thrown.again()) {
            afterwards(turn, campaign, who, hero, wish, thrown);
        }
    }

    private static Toss tossOf(Open hero, Wish wish) {
        var sheet = hero.sheet();
        return switch (wish.kind()) {
            case ABILITY, SKILL, SAVE, INITIATIVE, DEATH ->
                Toss.check(sheet, wish.kind(), wish.key(), wish.edge(), wish.bonus());
            case ATTACK -> Toss.attack(sheet, wish.key(), wish.edge(), wish.bonus());
            case DAMAGE, HEALING, TEMPORARY ->
                Toss.damage(
                        sheet, wish.key(), wish.twoHands(), wish.slot(), wish.extras(), wish.critical(), wish.bonus());
            case HIT_DIE -> Toss.hitDie(sheet, sidesOf(wish));
            case EFFECT -> Toss.feature(sheet, wish.key(), wish.bonus());
            case FREE -> throw new RefusedException(HeroProblem.CANNOT_ROLL_THAT);
        };
    }

    private static int sidesOf(Wish wish) {
        try {
            return Integer.parseInt(wish.key());
        } catch (NumberFormatException notANumber) {
            throw new RefusedException(HeroProblem.CANNOT_ROLL_THAT);
        }
    }

    /** What does not run out is always there. */
    private static void mustHaveLeft(String feature, Open hero) {
        var isOver =
                hero.sheet().resource(feature).filter(it -> hero.hero().play().usedOf(it.key()) >= it.most());
        if (isOver.isPresent()) {
            throw new RefusedException(HeroProblem.NOTHING_LEFT);
        }
    }

    private static void mustHaveLeft(int sides, Open hero) {
        var all = hero.sheet().body().hitDice().getOrDefault(sides, 0);
        if (hero.hero().play().hitDiceUsedOf(sides) >= all) {
            throw new RefusedException(HeroProblem.NOTHING_LEFT);
        }
    }

    /** Some rolls do something by themselves. The ones against somebody wait for whoever decides about them. */
    private void afterwards(
            HeroDesk.Turn turn, CampaignId campaign, AccountId who, Open hero, Wish wish, Thrown thrown) {
        var play = hero.hero().play();
        switch (wish.kind()) {
            case INITIATIVE -> figures.beginAt(campaign, who, hero.hero().id(), thrown.total());
            case DEATH -> {
                var natural = thrown.natural().orElse(thrown.total());
                turn.save(hero, hero.hero().playing(play.dying(play.deathSaves().after(natural, thrown.total()))));
                if (DeathSaves.bringsBack(natural)) {
                    figures.heal(campaign, who, hero.hero().id(), 1);
                }
            }
            case HIT_DIE -> {
                var sides = sidesOf(wish);
                turn.save(
                        hero,
                        hero.hero()
                                .playing(play.usingHitDice(sides, play.hitDiceUsedOf(sides) + 1)
                                        .dying(DeathSaves.NONE)));
                figures.heal(campaign, who, hero.hero().id(), Math.max(1, thrown.total()));
            }
            case EFFECT -> useUp(turn, campaign, who, hero, wish, thrown);
            default -> {
                // Only the dice.
            }
        }
    }

    /** Something like "second wind" is spent when it is rolled, and it is for whoever does it unless they say who for. */
    private void useUp(HeroDesk.Turn turn, CampaignId campaign, AccountId who, Open hero, Wish wish, Thrown thrown) {
        hero.sheet().resource(wish.key()).ifPresent(resource -> {
            var play = hero.hero().play();
            if (!resource.pool()) {
                turn.save(hero, hero.hero().playing(play.using(resource.key(), play.usedOf(resource.key()) + 1)));
            }
            if (wish.target().isPresent()) {
                return;
            }
            switch (resource.roll().orElseThrow().purpose()) {
                case HEAL -> figures.heal(campaign, who, hero.hero().id(), Math.max(0, thrown.total()));
                case TEMPORARY -> figures.protect(campaign, who, hero.hero().id(), Math.max(0, thrown.total()));
                case DAMAGE, CHECK -> {
                    // It is for somebody else, or only the number matters.
                }
            }
        });
    }

    /** What the DM has asked for. They have also said what it is, and whether whoever rolls can see it. */
    public void answer(
            CampaignId campaign,
            AccountId who,
            CreatureId id,
            UUID requestId,
            RollId roll,
            Edge edge,
            int bonus,
            List<Integer> byHand) {
        var turn = desk.turnOf(campaign, who);
        var hero = turn.open(id);
        var request = requests.find(campaign, requestId)
                .filter(it -> it.waitingFor(id).isPresent())
                .orElseThrow(() -> new RefusedException(HeroProblem.REQUEST_NOT_FOUND));
        var toss = Toss.check(
                hero.sheet(), request.kind(), request.key(), edge, Math.clamp(bonus, -BIGGEST_BONUS, BIGGEST_BONUS));
        var how = new How(
                roll,
                request.blind() ? Secrecy.BLIND : Secrecy.EVERYBODY,
                byHand,
                Optional.empty(),
                Optional.of(requestId));
        var thrown = dice.roll(campaign, turn.viewer(), hero, toss, how);
        var answered = request.answeredBy(
                id,
                new Result(Optional.of(roll), thrown.total(), thrown.natural().orElse(0)));
        requests.save(answered);
        events.publish(new RequestChanged(Optional.of(request), answered));
    }
}
