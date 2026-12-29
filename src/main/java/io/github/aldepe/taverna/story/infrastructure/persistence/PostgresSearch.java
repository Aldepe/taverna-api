package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.application.SearchPort;
import io.github.aldepe.taverna.story.domain.Found;
import io.github.aldepe.taverna.story.domain.Found.Fragment;
import io.github.aldepe.taverna.story.domain.Found.InNote;
import io.github.aldepe.taverna.story.domain.Found.InPage;
import io.github.aldepe.taverna.story.domain.NoteId;
import io.github.aldepe.taverna.story.domain.PageId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Asks PostgreSQL. The rules about who can read each thing are the ones of the domain, and here they are part of the
 * question. A campaign is small enough to look at all of it, so there is no index for the words.
 */
@Repository
class PostgresSearch implements SearchPort {

    /** Two characters that nobody writes, around each word that was asked for. */
    private static final char BEGINS = '\uE000';

    private static final char ENDS = '\uE001';
    private static final String HOW =
            "StartSel=" + BEGINS + ", StopSel=" + ENDS + ", MaxWords=24, MinWords=10, ShortWord=2";

    private static final String QUESTION = """
            with asked as (select to_tsquery('story', :words) as query),
            readable as (
                select p.id, case when :dm then p.words else p.players_words end as words
                from page p
                where p.campaign_id = :campaign
                  and (:dm or p.shown_to_all
                       or exists (select 1 from page_reader r where r.page_id = p.id and r.account_id = :who))
            ),
            found as (
                select p.id as page_id, cast(null as uuid) as note_id, ts_rank(p.words, query) as rank,
                       cast(null as text) as said
                from readable p cross join asked
                where p.words @@ query
                union all
                select c.page_id, null, ts_rank(case when :dm then c.words else c.players_words end, query),
                       concat_ws('. ', case when :dm then nullif(c.cue, '') end, nullif(c.title, ''),
                                 nullif(c.plain, ''))
                from piece c join readable p on p.id = c.page_id cross join asked
                where case when :dm then c.words else c.players_words end @@ query
                  and (:dm or c.shown_to_all
                       or exists (select 1 from piece_reader r where r.piece_id = c.id and r.account_id = :who))
                union all
                select null, n.id, ts_rank(n.words, query), concat_ws('. ', nullif(n.title, ''), nullif(n.plain, ''))
                from note n cross join asked
                where n.campaign_id = :campaign and n.words @@ query
                  and (:dm or n.shared or n.author_id = :who)
            )
            select page_id, note_id,
                   ts_headline('story', (array_agg(said order by rank desc) filter (where said is not null))[1],
                               (select query from asked), :how) as said
            from found
            group by page_id, note_id
            order by max(rank) desc, page_id, note_id
            limit 30
            """;

    private final JdbcClient database;

    PostgresSearch(JdbcClient database) {
        this.database = database;
    }

    @Override
    public List<Found> look(CampaignId campaign, Viewer viewer, List<String> words) {
        return database.sql(QUESTION)
                .param("words", words.stream().map(word -> "'" + word + "':*").collect(Collectors.joining(" & ")))
                .param("campaign", campaign.value())
                .param("who", viewer.account().value())
                .param("dm", viewer.dm())
                .param("how", HOW)
                .query((row, number) -> {
                    var page = row.getObject("page_id", UUID.class);
                    var place = page == null
                            ? new InNote(new NoteId(row.getObject("note_id", UUID.class)))
                            : new InPage(new PageId(page));
                    return new Found(place, fragments(row.getString("said")));
                })
                .list();
    }

    /** Without anything around, what was found is the title. */
    private static List<Fragment> fragments(String said) {
        var fragments = new ArrayList<Fragment>();
        if (said != null) {
            var wanted = false;
            for (var part : said.split("(?=[" + BEGINS + ENDS + "])")) {
                var text = part;
                if (!part.isEmpty() && (part.charAt(0) == BEGINS || part.charAt(0) == ENDS)) {
                    wanted = part.charAt(0) == BEGINS;
                    text = part.substring(1);
                }
                if (!text.isEmpty()) {
                    fragments.add(new Fragment(text, wanted));
                }
            }
        }
        return fragments;
    }
}
