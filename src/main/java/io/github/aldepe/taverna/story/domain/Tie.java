package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * What something has to do with something else: Brais "is the father of" Elvira. The other way round it can have other
 * words, "is the daughter of", and without them it reads the same from both sides. The DM writes them, and each player
 * the ones of their character. Its author always sees it, but nobody sees a tie with something that they do not know.
 */
public record Tie(
        TieId id,
        CampaignId campaign,
        TieEnd from,
        TieEnd to,
        TieKind kind,
        String words,
        String back,
        Optional<AccountId> author,
        Readers readers,
        int version) {

    public static final int MAX_WORDS_LENGTH = 60;

    public Tie {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(readers, "readers");
        if (from.equals(to)) {
            throw new RefusedException(StoryProblem.TIE_NOT_VALID);
        }
        words = Texts.name(words, MAX_WORDS_LENGTH, StoryProblem.TIE_NOT_VALID);
        back = back.isBlank() ? "" : Texts.name(back, MAX_WORDS_LENGTH, StoryProblem.TIE_NOT_VALID);
    }

    /** The version is the one that was on the screen of whoever has written this. */
    public Tie changed(TieKind newKind, String newWords, String newBack, Readers newReaders, int versionTheySaw) {
        if (versionTheySaw != version) {
            throw new RefusedException(StoryProblem.TIE_CHANGED);
        }
        return new Tie(id, campaign, from, to, newKind, newWords, newBack, author, newReaders, version + 1);
    }

    public List<PageId> pages() {
        return Stream.of(from, to).flatMap(end -> end.aPage().stream()).toList();
    }

    public boolean isOf(AccountId account) {
        return author.filter(account::equals).isPresent();
    }

    /** The DM can also change the ones of the players. */
    public boolean obeys(Viewer viewer) {
        return viewer.dm() || isOf(viewer.account());
    }

    public Optional<SeenTie> seenBy(Viewer viewer, Shown shown) {
        var isForThem = obeys(viewer) || readers.include(viewer.account());
        if (!isForThem || !from.knownTo(viewer, shown) || !to.knownTo(viewer, shown)) {
            return Optional.empty();
        }
        return Optional.of(new SeenTie(
                id,
                from,
                to,
                kind,
                words,
                back,
                !viewer.dm() && !readers.everybody(),
                Optional.of(new SeenTie.Backstage(readers, version)).filter(it -> obeys(viewer))));
    }
}
