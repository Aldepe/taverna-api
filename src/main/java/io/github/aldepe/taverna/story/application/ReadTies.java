package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Mention;
import io.github.aldepe.taverna.story.domain.SeenTie;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** What everything has to do with everything, as far as somebody knows. */
@UseCase
public class ReadTies {

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final PieceRepositoryPort pieces;
    private final TieRepositoryPort ties;

    ReadTies(Scribe scribe, PageRepositoryPort pages, PieceRepositoryPort pieces, TieRepositoryPort ties) {
        this.scribe = scribe;
        this.pages = pages;
        this.pieces = pieces;
        this.ties = ties;
    }

    /** The mentions are not written by anybody: they are where a page comes out in another one. */
    public record Answer(List<SeenTie> ties, List<Mention> mentions) {}

    public Answer execute(CampaignId campaign, AccountId who) {
        var viewer = scribe.member(campaign, who);
        var written = ties.in(campaign);
        var pointing = pieces.pointing(campaign);
        var shown = pages.readersOf(
                campaign,
                Stream.concat(
                                written.stream().flatMap(tie -> tie.pages().stream()),
                                pointing.stream()
                                        .flatMap(piece ->
                                                Stream.concat(Stream.of(piece.page()), Mention.pointedAtBy(piece))))
                        .distinct()
                        .toList());
        return new Answer(
                written.stream()
                        .map(tie -> tie.seenBy(viewer, shown))
                        .flatMap(Optional::stream)
                        .toList(),
                Mention.seenBy(viewer, pointing, shown));
    }
}
