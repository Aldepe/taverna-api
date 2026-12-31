package io.github.aldepe.taverna.logbook.infrastructure;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.logbook.application.LogbookPort;
import io.github.aldepe.taverna.logbook.domain.Written;
import io.github.aldepe.taverna.platform.Caller;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.Logbook;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
class PostgresLogbook implements Logbook, LogbookPort, CampaignChanges {

    private static final Duration KEPT = Duration.ofDays(180);

    /** In between, it is still the same visit, or the same person who does not remember their password. */
    private static final Duration IN_A_ROW = Duration.ofHours(3);

    private static final Set<Happening> REPEATED = Set.of(Happening.CAME_IN, Happening.WRONG_PASSWORD);
    private static final int LONGEST = 200;
    private static final int LONGEST_BROWSER = 300;

    private final JdbcClient database;
    private final EntityManager entities;
    private final Clock clock;
    private final TransactionTemplate withTheRest;
    private final TransactionTemplate apart;

    PostgresLogbook(JdbcClient database, EntityManager entities, Clock clock, PlatformTransactionManager transactions) {
        this.database = database;
        this.entities = entities;
        this.clock = clock;
        this.withTheRest = new TransactionTemplate(transactions);
        this.apart = new TransactionTemplate(transactions);
        this.apart.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Where somebody is, which is only known while they are asking for something. */
    private record Place(boolean outside, String browser) {

        static Place now() {
            if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
                return new Place(false, "");
            }
            HttpServletRequest request = attributes.getRequest();
            var browser = Optional.ofNullable(request.getHeader(HttpHeaders.USER_AGENT))
                    .orElse("");
            return new Place(!Caller.of(request).isNear(), cut(browser, LONGEST_BROWSER));
        }
    }

    private static String cut(String text, int longest) {
        return text.substring(0, Math.min(text.length(), longest));
    }

    @Override
    public void write(Line line) {
        var place = Place.now();
        var how = line.what() == Happening.WRONG_PASSWORD ? apart : withTheRest;
        how.executeWithoutResult(status -> {
            // The names are read from the tables, and Hibernate may still have something to write in them.
            entities.flush();
            if (!REPEATED.contains(line.what()) || !isAgain(line, place)) {
                add(line, place);
            }
            database.sql("delete from logbook where last_at < :old")
                    .param("old", ago(KEPT))
                    .update();
        });
    }

    private OffsetDateTime ago(Duration time) {
        return clock.instant().minus(time).atOffset(ZoneOffset.UTC);
    }

    private boolean isAgain(Line line, Place place) {
        return database.sql("""
                        update logbook set last_at = :now, times = times + 1
                        where id = (select max(id) from logbook
                                    where what = :what and account_id is not distinct from cast(:who as uuid)
                                      and browser = :browser and from_outside = :outside and last_at > :recent)
                        """)
                        .param("now", ago(Duration.ZERO))
                        .param("recent", ago(IN_A_ROW))
                        .param("what", line.what().name())
                        .param("who", idOf(line.who()), Types.OTHER)
                        .param("browser", place.browser())
                        .param("outside", place.outside())
                        .update()
                > 0;
    }

    private void add(Line line, Place place) {
        database.sql("""
                        insert into logbook (what, account_id, account_name, campaign_id, campaign_name, kind, about,
                                             from_outside, browser, happened_at, last_at, times)
                        values (:what, :who, coalesce((select name from account where id = :who), ''),
                                :campaign, coalesce((select name from campaign where id = :campaign), ''),
                                :kind, :about, :outside, :browser, :now, :now, 1)
                        """)
                .param("what", line.what().name())
                .param("who", idOf(line.who()), Types.OTHER)
                .param("campaign", line.campaign().map(CampaignId::value).orElse(null), Types.OTHER)
                .param("kind", line.kind().map(Enum::name).orElse(null), Types.VARCHAR)
                .param("about", cut(line.about(), LONGEST))
                .param("outside", place.outside())
                .param("browser", place.browser())
                .param("now", ago(Duration.ZERO))
                .update();
    }

    private static UUID idOf(Optional<AccountId> who) {
        return who.map(AccountId::value).orElse(null);
    }

    @Override
    public void joined(CampaignId campaign, AccountId account) {
        write(Line.in(campaign, Happening.JOINED, account));
    }

    /** If somebody else is asking for it, they have been taken out. */
    @Override
    public void left(CampaignId campaign, AccountId account) {
        var asking = Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .map(it -> it.getPrincipal() instanceof SignedInAccount me ? me.id() : account)
                .orElse(account);
        if (asking.equals(account)) {
            write(Line.in(campaign, Happening.LEFT, account));
        } else {
            var name = database.sql("select name from account where id = :id")
                    .param("id", account.value())
                    .query(String.class)
                    .single();
            write(new Line(Happening.TAKEN_OUT, Optional.of(asking), Optional.of(campaign), Optional.empty(), name));
        }
    }

    @Override
    public List<Written> read(AccountId reader, OptionalLong before, int most) {
        return database.sql("""
                        select l.*, l.kind is null or l.kind = 'CAMPAIGN' or l.account_id = :reader or exists (
                                   select from campaign_member m
                                   where m.campaign_id = l.campaign_id and m.account_id = :reader and m.role = 'DM') as can_know
                        from logbook l
                        where l.id < :before
                        order by l.id desc
                        limit :most
                        """)
                .param("reader", reader.value())
                .param("before", before.orElse(Long.MAX_VALUE))
                .param("most", most)
                .query((row, number) -> toWritten(row))
                .list();
    }

    private static Written toWritten(ResultSet row) throws SQLException {
        var about = row.getBoolean("can_know") ? row.getString("about") : "";
        return new Written(
                row.getLong("id"),
                Happening.valueOf(row.getString("what")),
                row.getString("account_name"),
                row.getString("campaign_name"),
                Optional.ofNullable(row.getString("kind")).map(Deletable::valueOf),
                about.isEmpty() ? Optional.empty() : Optional.of(about),
                row.getBoolean("from_outside"),
                row.getString("browser"),
                row.getObject("happened_at", OffsetDateTime.class).toInstant(),
                row.getObject("last_at", OffsetDateTime.class).toInstant(),
                row.getInt("times"));
    }
}
