package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.heroes.application.HeroNotes.Moment;
import io.github.aldepe.taverna.heroes.domain.Hero;
import io.github.aldepe.taverna.heroes.domain.HeroProblem;
import io.github.aldepe.taverna.heroes.domain.Reckoning;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.tabletop.Figures;
import io.github.aldepe.taverna.tabletop.Figures.Appearance;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import io.github.aldepe.taverna.tabletop.Figures.Numbers;
import io.github.aldepe.taverna.tabletop.Figures.Update;
import java.util.List;
import java.util.Optional;

/**
 * Where every use case of the sheets begins. The changes of a campaign wait for each other, and they do it in the same
 * line as the ones of the table, because a sheet and its figure change together.
 */
@Helper
final class HeroDesk {

    private final CampaignSeats seats;
    private final Figures figures;
    private final HeroRepositoryPort heroes;
    private final HeroNotes notes;

    HeroDesk(CampaignSeats seats, Figures figures, HeroRepositoryPort heroes, HeroNotes notes) {
        this.seats = seats;
        this.figures = figures;
        this.heroes = heroes;
        this.notes = notes;
    }

    /** A sheet with its figure and with its numbers. */
    record Open(Hero hero, Figure figure, Reckoning sheet) {

        Moment moment() {
            return new Moment(hero, figure.owner(), sheet);
        }
    }

    Viewer member(CampaignId campaign, AccountId who) {
        return new Viewer(who, seats.asMember(campaign, who).dm());
    }

    Turn turnOf(CampaignId campaign, AccountId who) {
        var viewer = member(campaign, who);
        figures.hold(campaign);
        return new Turn(campaign, viewer);
    }

    Turn turnOfDm(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        return turnOf(campaign, who);
    }

    /** As it is on the table with these numbers. */
    static Update update(Appearance look, Reckoning sheet) {
        var body = sheet.body();
        return new Update(
                look,
                new Numbers(
                        body.hitPoints().whole(),
                        Math.max(0, body.armorClass().whole()),
                        body.initiative().bonus().whole(),
                        body.speedInWords(),
                        body.sightInTheDark()));
    }

    final class Turn {

        private final CampaignId campaign;
        private final Viewer viewer;

        private Turn(CampaignId campaign, Viewer viewer) {
            this.campaign = campaign;
            this.viewer = viewer;
        }

        Viewer viewer() {
            return viewer;
        }

        /** For whoever does not play with it, it does not exist. */
        Open open(CreatureId id) {
            return heroes.find(campaign, id)
                    .flatMap(hero -> figures.find(campaign, id).map(figure -> open(hero, figure)))
                    .filter(it -> viewer.dm()
                            || it.figure()
                                    .owner()
                                    .filter(viewer.account()::equals)
                                    .isPresent())
                    .orElseThrow(() -> new RefusedException(HeroProblem.HERO_NOT_FOUND));
        }

        List<Open> all() {
            return heroes.in(campaign).stream()
                    .flatMap(hero -> figures.find(campaign, hero.id()).map(figure -> open(hero, figure)).stream())
                    .toList();
        }

        private Open open(Hero hero, Figure figure) {
            return new Open(hero, figure, notes.reckon(hero, figure.exhaustion()));
        }

        /** Everything about it is worked out again, and the table finds out. */
        Open save(Open before, Hero after) {
            return save(
                    Optional.of(before),
                    before.figure(),
                    after,
                    before.figure().look(),
                    before.figure().owner());
        }

        Open save(Open before, Hero after, Appearance look, Optional<AccountId> owner) {
            return save(Optional.of(before), before.figure(), after, look, owner);
        }

        /** Somebody new. If there was already a figure on the table, it is that one. */
        Open begin(Figure figure, Hero hero, Appearance look, Optional<AccountId> owner) {
            return save(Optional.empty(), figure, hero, look, owner);
        }

        private Open save(
                Optional<Open> before, Figure figure, Hero after, Appearance look, Optional<AccountId> owner) {
            var sheet = notes.reckon(after, figure.exhaustion());
            figures.write(campaign, viewer.account(), after.id(), owner, update(look, sheet));
            heroes.save(after);
            notes.tell(before.map(Open::moment), new Moment(after, owner, sheet));
            return new Open(after, figure, sheet);
        }
    }
}
