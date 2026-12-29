package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Found;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/** Looks for something in the pages and the notes that somebody can read. */
@UseCase
public class SearchStory {

    static final int MAX_WORDS = 8;

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]{1,40}");

    private final Scribe scribe;
    private final SearchPort search;

    SearchStory(Scribe scribe, SearchPort search) {
        this.scribe = scribe;
        this.search = search;
    }

    public List<Found> execute(CampaignId campaign, AccountId who, String what) {
        var viewer = scribe.member(campaign, who);
        var words = WORD.matcher(what)
                .results()
                .map(MatchResult::group)
                .limit(MAX_WORDS)
                .toList();
        return words.isEmpty() ? List.of() : search.look(campaign, viewer, words);
    }
}
