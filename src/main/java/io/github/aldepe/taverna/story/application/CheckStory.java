package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.PieceKind;
import java.util.EnumSet;

/** The story of a campaign that has come in a file, read from the first page to the last one. */
@UseCase
public class CheckStory implements CampaignReader {

    private final ReadStory readStory;
    private final ReadTies readTies;
    private final PieceRepositoryPort pieces;
    private final NoteRepositoryPort notes;

    CheckStory(ReadStory readStory, ReadTies readTies, PieceRepositoryPort pieces, NoteRepositoryPort notes) {
        this.readStory = readStory;
        this.readTies = readTies;
        this.pieces = pieces;
        this.notes = notes;
    }

    @Override
    public void readAll(CampaignId campaign, AccountId dm) {
        readStory.execute(campaign, dm);
        readTies.execute(campaign, dm);
        pieces.in(campaign, EnumSet.allOf(PieceKind.class));
        notes.in(campaign);
    }
}
