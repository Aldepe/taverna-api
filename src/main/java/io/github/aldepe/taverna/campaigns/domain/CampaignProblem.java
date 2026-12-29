package io.github.aldepe.taverna.campaigns.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum CampaignProblem implements Reason {
    CAMPAIGN_NOT_FOUND(Kind.NOT_FOUND, "There is no such campaign, or it is not one of yours."),
    ONLY_THE_DM(Kind.NOT_ALLOWED, "Only the DM of the campaign can do this."),
    PLAYER_NOT_FOUND(Kind.NOT_FOUND, "This person is not a player of the campaign."),
    DM_CANNOT_LEAVE(Kind.CONFLICT, "A campaign cannot be left without its DM. It can be deleted."),
    STILL_A_DM(Kind.CONFLICT, "The campaigns where this person is the DM have to be deleted first."),
    CHANGED_MEANWHILE(Kind.CONFLICT, "Somebody has changed the campaign since it was opened."),
    INVITATION_NOT_VALID(Kind.NO_LONGER_VALID, "The invitation has expired, has been used up or has been cancelled."),
    INVITATION_LIMITS(Kind.NOT_ACCEPTABLE, "An invitation lasts from 1 to 30 days and is for 1 to 20 people."),
    NAME_NOT_VALID(Kind.NOT_ACCEPTABLE, "The name needs between 1 and 80 characters."),
    DESCRIPTION_TOO_LONG(Kind.NOT_ACCEPTABLE, "The description cannot have more than 2000 characters.");

    private final Kind kind;
    private final String explanation;

    CampaignProblem(Kind kind, String explanation) {
        this.kind = kind;
        this.explanation = explanation;
    }

    @Override
    public Kind kind() {
        return kind;
    }

    @Override
    public String explanation() {
        return explanation;
    }
}
