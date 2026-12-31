package io.github.aldepe.taverna.archive.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum ArchiveProblem implements Reason {
    NOT_IN_THE_TRASH(Kind.NOT_FOUND, "It is not in the trash any more, or it is not for whoever is asking."),
    NOWHERE_TO_GO_BACK(Kind.CONFLICT, "What it was in is not there any more. That has to come back first."),
    FILE_NOT_FOUND(Kind.NOT_FOUND, "The file is not here any more. They only stay for a while."),
    FILE_NOT_VALID(Kind.NOT_ACCEPTABLE, "This is not a campaign that Taverna has saved, or it is damaged."),
    FILE_TOO_NEW(Kind.NOT_ACCEPTABLE, "The campaign was saved by a later version of Taverna."),
    FILE_TOO_BIG(Kind.NOT_ACCEPTABLE, "The campaign is too big."),
    ANOTHER_ONE_IS_MOVING(
            Kind.UNAVAILABLE, "Another campaign is being saved or brought right now. It is only a matter of waiting."),
    NO_ROOM(Kind.UNAVAILABLE, "There is not enough room in the disk for this.");

    private final Kind kind;
    private final String explanation;

    ArchiveProblem(Kind kind, String explanation) {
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
