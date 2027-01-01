package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.heroes.application.HeroDesk.Open;
import io.github.aldepe.taverna.heroes.application.HeroDice.How;
import io.github.aldepe.taverna.heroes.domain.HeroProblem;
import io.github.aldepe.taverna.heroes.domain.Play;
import io.github.aldepe.taverna.heroes.domain.Play.Concentration;
import io.github.aldepe.taverna.heroes.domain.Reckoning.KnownSpell;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Pact;
import io.github.aldepe.taverna.heroes.domain.Toss;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.Optional;

/**
 * Pays for a spell, begins to concentrate on it if it needs that, and rolls whatever it says. If it needs an attack, only
 * that: the damage comes later, if it hits.
 */
@UseCase
public class CastSpell {

    private final HeroDesk desk;
    private final HeroDice dice;

    CastSpell(HeroDesk desk, HeroDice dice) {
        this.desk = desk;
        this.dice = dice;
    }

    /** What the spell costs. */
    public enum Payment {
        SLOT,
        PACT_SLOT,
        /** One of the times that a feature lets them do it. */
        FREE,
        /** A cantrip, a ritual, or something that they can always do. */
        NOTHING
    }

    public record Wish(
            RollId id,
            String spell,
            Payment payment,
            int slot,
            Edge edge,
            int bonus,
            Optional<TokenId> target,
            List<Integer> byHand,
            boolean secret) {

        public Wish {
            byHand = List.copyOf(byHand);
            bonus = Math.clamp(bonus, -RollForHero.BIGGEST_BONUS, RollForHero.BIGGEST_BONUS);
        }
    }

    public void execute(CampaignId campaign, AccountId who, CreatureId id, Wish wish) {
        var turn = desk.turnOf(campaign, who);
        var hero = turn.open(id);
        var spell =
                hero.sheet().spell(wish.spell()).orElseThrow(() -> new RefusedException(HeroProblem.CANNOT_ROLL_THAT));
        if (wish.secret() && !turn.viewer().dm()) {
            throw new RefusedException(HeroProblem.CANNOT_ROLL_THAT);
        }
        var level = levelOf(hero, spell, wish);
        var play = paid(hero, spell, wish, level);
        if (rolls(turn, campaign, hero, spell, wish, level)) {
            // It had already arrived, and it was paid for then.
            return;
        }
        var card = spell.card();
        var after = card.concentration()
                ? play.concentratingOn(Optional.of(new Concentration(Optional.of(card.id()), card.name())))
                : play;
        if (!after.equals(hero.hero().play())) {
            turn.save(hero, hero.hero().playing(after));
        }
    }

    /** With which level it is cast. The slots of a pact are all of the same one. */
    private static int levelOf(Open hero, KnownSpell spell, Wish wish) {
        var least = spell.card().level();
        var level = switch (wish.payment()) {
            case SLOT -> wish.slot();
            case PACT_SLOT ->
                hero.sheet()
                        .magic()
                        .pact()
                        .map(Pact::level)
                        .orElseThrow(() -> new RefusedException(HeroProblem.NOTHING_LEFT));
            case FREE, NOTHING -> least;
        };
        if (level < least) {
            throw new RefusedException(HeroProblem.CANNOT_ROLL_THAT);
        }
        return level;
    }

    private static Play paid(Open hero, KnownSpell spell, Wish wish, int level) {
        var play = hero.hero().play();
        var magic = hero.sheet().magic();
        return switch (wish.payment()) {
            case SLOT -> play.usingSlots(level, oneMore(play.slotsUsedOf(level), magic.slotsOf(level)));
            case PACT_SLOT ->
                play.usingPactSlots(
                        oneMore(play.pactSlots(), magic.pact().orElseThrow().slots()));
            case FREE -> {
                var resource = spell.free()
                        .flatMap(hero.sheet()::resource)
                        .orElseThrow(() -> new RefusedException(HeroProblem.NOTHING_LEFT));
                yield play.using(resource.key(), oneMore(play.usedOf(resource.key()), resource.most()));
            }
            case NOTHING -> play;
        };
    }

    private static int oneMore(int used, int most) {
        if (used >= most) {
            throw new RefusedException(HeroProblem.NOTHING_LEFT);
        }
        return used + 1;
    }

    /** Says whether it had already been rolled. */
    private boolean rolls(HeroDesk.Turn turn, CampaignId campaign, Open hero, KnownSpell spell, Wish wish, int level) {
        var toss = Toss.needsAnAttack(spell)
                ? Optional.of(Toss.attack(hero.sheet(), spell.key(), wish.edge(), wish.bonus()))
                : Optional.of(spell)
                        .filter(Toss::hasSomethingToRoll)
                        .map(it -> Toss.damage(hero.sheet(), it.key(), false, level, List.of(), false, wish.bonus()));
        return toss.map(it -> dice.roll(
                                campaign,
                                turn.viewer(),
                                hero,
                                it,
                                new How(
                                        wish.id(),
                                        wish.secret() ? Secrecy.ONLY_DM : Secrecy.EVERYBODY,
                                        wish.byHand(),
                                        wish.target(),
                                        Optional.empty()))
                        .again())
                .orElse(false);
    }
}
