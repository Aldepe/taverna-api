package io.github.aldepe.taverna.campaigns.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Texts;
import java.time.Instant;
import java.util.Objects;

/** The version changes each time it is saved, to notice when two people edit it at once. */
public record Campaign(CampaignId id, String name, String description, Instant createdAt, int version) {

    public static final int MAX_NAME_LENGTH = 80;
    public static final int MAX_DESCRIPTION_LENGTH = 2000;

    public Campaign {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        name = Texts.name(name, MAX_NAME_LENGTH, CampaignProblem.NAME_NOT_VALID);
        description = Texts.paragraphs(description, MAX_DESCRIPTION_LENGTH, CampaignProblem.DESCRIPTION_TOO_LONG);
    }

    public static Campaign createdAt(Instant now, String name, String description) {
        return new Campaign(CampaignId.random(), name, description, now, 0);
    }

    /** The version is the one that was on the screen of whoever edited it. */
    public Campaign edited(String newName, String newDescription, int editedVersion) {
        return new Campaign(id, newName, newDescription, createdAt, editedVersion);
    }
}
