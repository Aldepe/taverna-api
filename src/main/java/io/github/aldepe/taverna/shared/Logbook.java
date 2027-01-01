package io.github.aldepe.taverna.shared;

import java.util.Objects;
import java.util.Optional;

/** Where who comes in and what is deleted are written down, for whoever looks after Taverna. */
public interface Logbook {

    enum Happening {
        CAME_IN,
        SIGNED_IN,
        WRONG_PASSWORD,
        PASSWORD_CHANGED,
        PASSWORD_RESET,
        ACCOUNT_CREATED,
        ACCOUNT_DELETED,
        JOINED,
        LEFT,
        TAKEN_OUT,
        THROWN_AWAY,
        BROUGHT_BACK,
        DELETED_FOR_GOOD,
        CAMPAIGN_SAVED,
        CAMPAIGN_BROUGHT,
        CAMPAIGN_RECOVERED
    }

    /**
     * @param who nobody, when Taverna does not know them
     * @param kind what kind of thing it was, when it was about one
     * @param about the name of that thing
     */
    record Line(
            Happening what,
            Optional<AccountId> who,
            Optional<CampaignId> campaign,
            Optional<Deletable> kind,
            String about) {

        public Line {
            Objects.requireNonNull(what, "what");
            Objects.requireNonNull(who, "who");
            Objects.requireNonNull(campaign, "campaign");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(about, "about");
        }

        public static Line of(Happening what, AccountId who) {
            return new Line(what, Optional.of(who), Optional.empty(), Optional.empty(), "");
        }

        public static Line in(CampaignId campaign, Happening what, AccountId who) {
            return new Line(what, Optional.of(who), Optional.of(campaign), Optional.empty(), "");
        }
    }

    /**
     * It goes with everything else that is being done, so if that is undone, this was not true either. Except for what has
     * gone wrong, which stays.
     */
    void write(Line line);
}
