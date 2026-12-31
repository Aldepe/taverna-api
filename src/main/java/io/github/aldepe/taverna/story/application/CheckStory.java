package io.github.aldepe.taverna.story.application;

import static io.github.aldepe.taverna.archive.CampaignReader.mustFit;
import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.EnumSet;
import java.util.List;

/** The story of a campaign that has come in a file, read from the first page to the last one. */
@UseCase
public class CheckStory implements CampaignReader {

    /** More people than have ever played in a campaign. */
    private static final long SEATS = 20;

    private final ReadStory readStory;
    private final PageRepositoryPort pages;
    private final ReadTies readTies;
    private final PieceRepositoryPort pieces;
    private final NoteRepositoryPort notes;

    CheckStory(
            ReadStory readStory,
            PageRepositoryPort pages,
            ReadTies readTies,
            PieceRepositoryPort pieces,
            NoteRepositoryPort notes) {
        this.readStory = readStory;
        this.pages = pages;
        this.readTies = readTies;
        this.pieces = pieces;
        this.notes = notes;
    }

    @Override
    public void readAll(CampaignId campaign, AccountId dm) {
        var all = pages.in(campaign);
        mustFit(all.size(), AddPage.MAX_PAGES, StoryProblem.TOO_MANY_PAGES);
        mustHaveAnEnd(all);
        readStory.execute(campaign, dm);
        pieces.in(campaign, EnumSet.allOf(PieceKind.class)).stream()
                .collect(groupingBy(Piece::page, counting()))
                .values()
                .forEach(some -> mustFit(some, WritePieces.MAX_PIECES, StoryProblem.TOO_MANY_PIECES));
        // Each person has their own limit, and what was of somebody who does not come back is of the DM now.
        mustFit(readTies.execute(campaign, dm).ties().size(), SEATS * WriteTies.MAX_TIES, StoryProblem.TOO_MANY_TIES);
        mustFit(notes.in(campaign).size(), SEATS * WriteNotes.MAX_NOTES, StoryProblem.TOO_MANY_NOTES);
    }

    /** A city inside one of its own streets would never be found again, and whoever looked for it would not stop. */
    private static void mustHaveAnEnd(List<Page> pages) {
        var parents = pages.stream()
                .filter(page -> page.parent().isPresent())
                .collect(toMap(Page::id, page -> page.parent().get()));
        for (var page : pages) {
            var steps = 0;
            for (var up = page.id(); up != null; up = parents.get(up)) {
                steps++;
                if (steps > pages.size()) {
                    throw new RefusedException(StoryProblem.PAGE_NOT_VALID);
                }
            }
        }
    }
}
