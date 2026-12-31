package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.archive.Trash;
import io.github.aldepe.taverna.archive.Trash.Discard;
import io.github.aldepe.taverna.heroes.domain.Build;
import io.github.aldepe.taverna.heroes.domain.Hero;
import io.github.aldepe.taverna.heroes.domain.HeroProblem;
import io.github.aldepe.taverna.heroes.domain.Play.Form;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.Figures;
import io.github.aldepe.taverna.tabletop.Figures.Appearance;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import java.util.Optional;

/**
 * Each player makes their own characters and changes them, and the DM can do it with anybody's. One that was already on
 * the table without a sheet can get one, and it goes on being the same.
 */
@UseCase
public class WriteHero {

    static final int MOST_OF_A_PLAYER = 20;
    static final int MOST_OF_A_CAMPAIGN = 200;

    private final HeroDesk desk;
    private final Figures figures;
    private final HeroRepositoryPort heroes;
    private final ImageLibrary images;
    private final Trash trash;

    WriteHero(HeroDesk desk, Figures figures, HeroRepositoryPort heroes, ImageLibrary images, Trash trash) {
        this.desk = desk;
        this.figures = figures;
        this.heroes = heroes;
        this.images = images;
        this.trash = trash;
    }

    /** What is written on the sheet. Only the DM says who plays with it. The version does not matter the first time. */
    public record Draft(String name, Emblem emblem, Optional<AccountId> owner, Build build, int version) {}

    public void execute(CampaignId campaign, AccountId who, CreatureId id, Draft draft) {
        var turn = desk.turnOf(campaign, who);
        var known = heroes.find(campaign, id);
        if (known.isEmpty()) {
            begin(turn, campaign, id, draft);
            return;
        }
        var before = turn.open(id);
        var owner = turn.viewer().dm() ? draft.owner() : before.figure().owner();
        var hero = rebuilt(turn, before.hero(), draft);
        var form = hero.play().form();
        if (form.isPresent()) {
            // They are an animal now. The medal is for when they come back.
            var newForm = new Form(
                    form.get().beast(),
                    form.get().image(),
                    Optional.of(draft.emblem()),
                    form.get().size());
            var look = named(before.figure().look(), draft.name());
            turn.save(before, hero.playing(hero.play().lookingLike(Optional.of(newForm))), look, owner);
            return;
        }
        var now = before.figure().look();
        var look = new Appearance(draft.name(), now.image(), Optional.of(draft.emblem()), now.size());
        turn.save(before, hero, look, owner);
    }

    private static Appearance named(Appearance look, String name) {
        return new Appearance(name, look.image(), look.emblem(), look.size());
    }

    /** The DM does not have to ask themself for permission. */
    private static Hero rebuilt(HeroDesk.Turn turn, Hero hero, Draft draft) {
        var levels = draft.build().levels().size();
        var granted = turn.viewer().dm() && levels > hero.granted() ? hero.upTo(levels) : hero;
        return granted.rebuilt(draft.build(), draft.version());
    }

    private void begin(HeroDesk.Turn turn, CampaignId campaign, CreatureId id, Draft draft) {
        var who = turn.viewer().account();
        var isTheDm = turn.viewer().dm();
        var owner = isTheDm ? draft.owner() : Optional.of(who);
        mustHaveRoom(campaign, who, isTheDm);
        var figure = figures.find(campaign, id);
        if (figure.filter(it -> it.hasSheet() || !isTheDm && !it.owner().equals(owner))
                .isPresent()) {
            throw new RefusedException(HeroProblem.ALREADY_IN_USE);
        }
        var levels = draft.build().levels().size();
        var granted = heroes.partyLevel(campaign);
        var hero = Hero.begun(id, campaign, draft.build(), isTheDm ? Math.max(granted, levels) : granted);
        var look = new Appearance(
                draft.name(),
                figure.flatMap(it -> it.look().image()),
                Optional.of(draft.emblem()),
                figure.map(it -> it.look().size()).orElse(1.0));
        turn.begin(figure.orElseGet(() -> nobody(id, look, owner)), hero, look, owner);
    }

    private static Figure nobody(CreatureId id, Appearance look, Optional<AccountId> owner) {
        return new Figure(id, look, owner, Optional.empty(), 0, false);
    }

    private void mustHaveRoom(CampaignId campaign, AccountId who, boolean isTheDm) {
        var all = figures.in(campaign).stream().filter(Figure::hasSheet).toList();
        var theirs = all.stream()
                .filter(it -> it.owner().filter(who::equals).isPresent())
                .count();
        if (all.size() >= MOST_OF_A_CAMPAIGN || !isTheDm && theirs >= MOST_OF_A_PLAYER) {
            throw new RefusedException(HeroProblem.TOO_MANY_HEROES);
        }
    }

    /** Its own image for its medal. The one that there was stays among the ones of the campaign. */
    public ImageId putPortrait(CampaignId campaign, AccountId who, CreatureId id, byte[] image) {
        var turn = desk.turnOf(campaign, who);
        var before = turn.open(id);
        var portrait = images.keepToken(campaign, before.figure().look().name(), image);
        change(turn, before, Optional.of(portrait));
        return portrait;
    }

    /** Back to the drawing. */
    public void takePortraitAway(CampaignId campaign, AccountId who, CreatureId id) {
        var turn = desk.turnOf(campaign, who);
        change(turn, turn.open(id), Optional.empty());
    }

    private static void change(HeroDesk.Turn turn, HeroDesk.Open before, Optional<ImageId> image) {
        var hero = before.hero();
        var look = before.figure().look();
        var owner = before.figure().owner();
        if (hero.play().form().isPresent()) {
            var form = hero.play().form().get();
            var newForm = new Form(form.beast(), image, form.emblem(), form.size());
            turn.save(before, hero.playing(hero.play().lookingLike(Optional.of(newForm))), look, owner);
        } else {
            turn.save(before, hero, new Appearance(look.name(), image, look.emblem(), look.size()), owner);
        }
    }

    /** With its figure. Each player can do it with theirs. */
    public void delete(CampaignId campaign, AccountId who, CreatureId id) {
        var turn = desk.turnOf(campaign, who);
        var name = turn.open(id).figure().look().name();
        trash.keeping(
                Discard.of(campaign, who, Deletable.CHARACTER, id.value(), name),
                () -> figures.remove(campaign, who, id));
    }
}
