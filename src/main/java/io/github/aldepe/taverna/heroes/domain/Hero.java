package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.List;
import java.util.Objects;

/**
 * The sheet of a character. The character itself is a creature of the table, with the same identifier, and there are its
 * name, its points and its states. The version changes with what has been chosen, which is what two people could be
 * editing at once.
 */
public record Hero(CreatureId id, CampaignId campaign, Build build, Play play, int granted, int version) {

    public Hero {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(build, "build");
        Objects.requireNonNull(play, "play");
        if (granted < 1 || granted > HeroClass.LEVELS) {
            throw new RefusedException(HeroProblem.HERO_NOT_VALID);
        }
    }

    public static Hero begun(CreatureId id, CampaignId campaign, Build build, int granted) {
        return new Hero(id, campaign, Build.EMPTY, Play.BEGINNING, granted, -1).with(build);
    }

    /** The version is the one that was on the screen, so that nobody undoes what they have not seen. */
    public Hero rebuilt(Build newBuild, int edited) {
        if (version != edited) {
            throw new RefusedException(HeroProblem.HERO_CHANGED);
        }
        return with(newBuild);
    }

    /**
     * Nobody goes up a level until the DM says so. The ones that they had and that the DM has taken back do not count, and
     * they are still there in case they come back.
     */
    private Hero with(Build newBuild) {
        var levels = newBuild.levels().size();
        if (levels > granted && levels > build.levels().size()) {
            throw new RefusedException(HeroProblem.LEVEL_NOT_GRANTED);
        }
        return new Hero(id, campaign, newBuild, play, granted, version + 1);
    }

    public Hero carrying(List<Belonging> things, Purse purse) {
        return new Hero(id, campaign, build.carrying(things, purse), play, granted, version + 1);
    }

    public Hero playing(Play newPlay) {
        return new Hero(id, campaign, build, newPlay, granted, version);
    }

    public Hero upTo(int level) {
        return new Hero(id, campaign, build, play, level, version);
    }
}
