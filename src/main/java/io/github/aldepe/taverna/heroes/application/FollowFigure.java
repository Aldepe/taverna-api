package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.heroes.application.HeroNotes.Moment;
import io.github.aldepe.taverna.heroes.domain.DeathSaves;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.CompanionGone;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.HeroGone;
import io.github.aldepe.taverna.heroes.domain.Play;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.FigureChanges;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import io.github.aldepe.taverna.tabletop.Figures.Points;
import io.github.aldepe.taverna.tabletop.Figures.Update;
import java.util.Optional;

/** What happens on the table and also matters in the sheet: somebody falls, gets up again or is more exhausted. */
@UseCase
public class FollowFigure implements FigureChanges {

    private final HeroRepositoryPort heroes;
    private final HeroNotes notes;
    private final HeroEventsPort events;

    FollowFigure(HeroRepositoryPort heroes, HeroNotes notes, HeroEventsPort events) {
        this.heroes = heroes;
        this.notes = notes;
        this.events = events;
    }

    @Override
    public Update changed(CampaignId campaign, AccountId by, Figure before, Figure after, boolean hurt) {
        var hero = heroes.find(campaign, after.id()).orElseThrow();
        var play = afterThat(hero.play(), pointsOf(before), pointsOf(after), hurt);
        var look = play.form().isEmpty() ? Forms.lookWithoutIt(after.look(), hero.play()) : after.look();
        var now = hero.playing(play);
        if (!now.equals(hero)) {
            heroes.save(now);
        }
        var sheet = notes.reckon(now, after.exhaustion());
        if (!now.equals(hero)
                || before.exhaustion() != after.exhaustion()
                || !before.owner().equals(after.owner())) {
            var old = new Moment(hero, before.owner(), notes.reckon(hero, before.exhaustion()));
            notes.tell(Optional.of(old), new Moment(now, after.owner(), sheet));
        }
        return HeroDesk.update(look, sheet);
    }

    /** They can act again, and so the sheet says. */
    @Override
    public void begins(CampaignId campaign, Figure figure) {
        var hero = heroes.find(campaign, figure.id()).orElseThrow();
        var ready = hero.playing(hero.play().beginningTheirTurn());
        if (!ready.equals(hero)) {
            heroes.save(ready);
            var sheet = notes.reckon(ready, figure.exhaustion());
            var old = new Moment(hero, figure.owner(), sheet);
            notes.tell(Optional.of(old), new Moment(ready, figure.owner(), sheet));
        }
    }

    private static int pointsOf(Figure figure) {
        return figure.points().map(Points::current).orElse(0);
    }

    /** Falling is the end of whatever they were thinking about, and of being an animal. */
    private static Play afterThat(Play play, int before, int after, boolean hurt) {
        if (after > 0) {
            return before == 0 ? play.dying(DeathSaves.NONE) : play;
        }
        if (before > 0) {
            return play.concentratingOn(Optional.empty()).lookingLike(Optional.empty());
        }
        return hurt ? play.dying(play.deathSaves().failing(1)) : play;
    }

    /** A companion does not have a sheet of its own, but it is in the one of whoever it goes with. */
    @Override
    public void gone(CampaignId campaign, Figure figure) {
        if (figure.hasSheet()) {
            events.publish(new HeroGone(campaign, figure.id()));
            return;
        }
        heroes.companionsIn(campaign).stream()
                .filter(it -> it.id().equals(figure.id()))
                .findFirst()
                .ifPresent(it -> events.publish(new CompanionGone(campaign, figure.owner(), it)));
    }
}
