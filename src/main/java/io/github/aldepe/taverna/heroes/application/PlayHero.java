package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.heroes.domain.DeathSaves;
import io.github.aldepe.taverna.heroes.domain.Play;
import io.github.aldepe.taverna.heroes.domain.Play.Concentration;
import io.github.aldepe.taverna.heroes.domain.Reckoning;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Pact;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Resource;
import io.github.aldepe.taverna.rulebook.Rest;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.Figures;
import java.util.Map;
import java.util.Optional;

/** What a character spends and gets back while they play. */
@UseCase
public class PlayHero {

    private final HeroDesk desk;
    private final Figures figures;

    PlayHero(HeroDesk desk, Figures figures) {
        this.desk = desk;
        this.figures = figures;
    }

    /**
     * Only what is there changes. Each number is all of what has been spent, and not one more, so that repeating it is
     * safe. To stop concentrating, there is a concentration with nothing in it.
     */
    public record Changes(
            Map<String, Integer> used,
            Map<Integer, Integer> slots,
            Optional<Integer> pactSlots,
            Map<Integer, Integer> hitDice,
            Optional<DeathSaves> deathSaves,
            Optional<Boolean> inspired,
            Optional<Optional<Concentration>> concentration) {}

    public void change(CampaignId campaign, AccountId who, CreatureId id, Changes changes) {
        var turn = desk.turnOf(campaign, who);
        var before = turn.open(id);
        var after = with(before.hero().play(), before.sheet(), changes);
        if (!after.equals(before.hero().play())) {
            turn.save(before, before.hero().playing(after));
        }
    }

    private static Play with(Play play, Reckoning sheet, Changes changes) {
        var after = play;
        for (var each : changes.used().entrySet()) {
            var isOfTheTurn = Play.PARTS_OF_A_TURN.contains(each.getKey());
            var most = isOfTheTurn
                    ? 1
                    : sheet.resource(each.getKey()).map(Resource::most).orElse(0);
            after = after.using(each.getKey(), Math.clamp(each.getValue(), 0, most));
        }
        for (var each : changes.slots().entrySet()) {
            var most = sheet.magic().slotsOf(each.getKey());
            after = after.usingSlots(each.getKey(), Math.clamp(each.getValue(), 0, most));
        }
        if (changes.pactSlots().isPresent()) {
            var most = sheet.magic().pact().map(Pact::slots).orElse(0);
            after = after.usingPactSlots(Math.clamp(changes.pactSlots().get(), 0, most));
        }
        for (var each : changes.hitDice().entrySet()) {
            var most = sheet.body().hitDice().getOrDefault(each.getKey(), 0);
            after = after.usingHitDice(each.getKey(), Math.clamp(each.getValue(), 0, most));
        }
        after = changes.deathSaves().map(after::dying).orElse(after);
        after = changes.inspired().map(after::inspired).orElse(after);
        return changes.concentration().map(after::concentratingOn).orElse(after);
    }

    /** With a long one, also the points, and whoever was an animal is themself again. */
    public void rest(CampaignId campaign, AccountId who, CreatureId id, Rest rest) {
        var turn = desk.turnOf(campaign, who);
        var before = turn.open(id);
        var hero = before.hero();
        var rested = hero.playing(hero.play().rested(rest, before.sheet()));
        if (rest == Rest.SHORT) {
            turn.save(before, rested);
            return;
        }
        var look = Forms.lookWithoutIt(before.figure().look(), hero.play());
        turn.save(before, rested, look, before.figure().owner());
        figures.restore(campaign, who, id);
        // Somebody who was exhausted is a bit less, and some numbers depend on that.
        var after = turn.open(id);
        turn.save(after, after.hero());
    }
}
