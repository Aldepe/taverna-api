package io.github.aldepe.taverna.heroes.application;

import static java.util.stream.Collectors.groupingBy;

import io.github.aldepe.taverna.heroes.domain.Build;
import io.github.aldepe.taverna.heroes.domain.Companion;
import io.github.aldepe.taverna.heroes.domain.Hero;
import io.github.aldepe.taverna.heroes.domain.HeroProblem;
import io.github.aldepe.taverna.heroes.domain.OpenHero;
import io.github.aldepe.taverna.heroes.domain.Play;
import io.github.aldepe.taverna.heroes.domain.Reckoning;
import io.github.aldepe.taverna.heroes.domain.SeenHero;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.Figures;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import java.util.List;

/** The characters of a campaign, for each person as much of them as they can see. */
@UseCase
public class ReadHeroes {

    private final HeroDesk desk;
    private final Figures figures;
    private final HeroRepositoryPort heroes;
    private final Rulebooks rulebooks;
    private final HeroNotes notes;

    ReadHeroes(HeroDesk desk, Figures figures, HeroRepositoryPort heroes, Rulebooks rulebooks, HeroNotes notes) {
        this.desk = desk;
        this.figures = figures;
        this.heroes = heroes;
        this.rulebooks = rulebooks;
        this.notes = notes;
    }

    public record Party(int level, List<SeenHero> heroes) {}

    public Party all(CampaignId campaign, AccountId who) {
        var viewer = desk.member(campaign, who);
        var companions = heroes.companionsIn(campaign).stream().collect(groupingBy(Companion::hero));
        var seen = heroes.in(campaign).stream()
                .flatMap(hero -> figures
                        .find(campaign, hero.id())
                        .map(figure -> open(hero, figure, companions.getOrDefault(hero.id(), List.of())))
                        .stream())
                .map(hero -> hero.seenBy(viewer))
                .toList();
        return new Party(heroes.partyLevel(campaign), seen);
    }

    public SeenHero one(CampaignId campaign, AccountId who, CreatureId id) {
        var viewer = desk.member(campaign, who);

        var companions = heroes.companionsIn(campaign).stream()
                .filter(it -> it.hero().equals(id))
                .toList();
        return heroes.find(campaign, id)
                .flatMap(hero -> figures.find(campaign, id).map(figure -> open(hero, figure, companions)))
                .map(hero -> hero.seenBy(viewer))
                .orElseThrow(() -> new RefusedException(HeroProblem.HERO_NOT_FOUND));
    }

    private OpenHero open(Hero hero, Figure figure, List<Companion> companions) {
        return new OpenHero(hero, notes.reckon(hero, figure.exhaustion()), figure.owner(), companions);
    }

    /** What a sheet would be like, without saving it. For whoever is making one. */
    public Reckoning tryOut(CampaignId campaign, AccountId who, Build build) {
        desk.member(campaign, who);
        return rulebooks.reckon(build, Play.BEGINNING, HeroClass.LEVELS, 0, notes.dmOf(campaign));
    }
}
