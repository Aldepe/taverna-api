package io.github.aldepe.taverna.archive.application;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.archive.application.CampaignFilePort.Opened;
import io.github.aldepe.taverna.archive.application.CampaignRowsPort.Moved;
import io.github.aldepe.taverna.archive.domain.ArchiveProblem;
import io.github.aldepe.taverna.archive.domain.SavedCampaign;
import io.github.aldepe.taverna.archive.domain.SavedCampaign.Person;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.images.ImageFiles;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Logbook;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import io.github.aldepe.taverna.shared.Logbook.Line;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Brings a campaign from a file. It is always a new one, whose DM is whoever brings it, so it never touches another one,
 * not even the one that it came from.
 */
@UseCase
public class BringCampaign {

    private static final Logger LOG = System.getLogger(BringCampaign.class.getName());

    private final CampaignRowsPort rows;
    private final CampaignFilePort files;
    private final ImageFiles images;
    private final AccountDirectory accounts;
    private final List<CampaignReader> readers;
    private final Logbook logbook;

    public BringCampaign(
            CampaignRowsPort rows,
            CampaignFilePort files,
            ImageFiles images,
            AccountDirectory accounts,
            List<CampaignReader> readers,
            Logbook logbook) {
        this.rows = rows;
        this.files = files;
        this.images = images;
        this.accounts = accounts;
        this.readers = List.copyOf(readers);
        this.logbook = logbook;
    }

    /** @param comeBack who would be in it again, because they were in it and have an account here */
    public record Preview(SavedCampaign campaign, Set<AccountId> comeBack) {}

    /** What there is in the file, without bringing anything yet. */
    public Preview look(Path file, AccountId who) {
        try (var opened = open(file)) {
            return new Preview(opened.about(), whoComesBack(opened.about(), who));
        }
    }

    public CampaignId execute(Path file, AccountId who) {
        return bring(file, who, Happening.CAMPAIGN_BROUGHT, who);
    }

    /** From an old copy, which somebody else can have asked for. */
    public CampaignId recover(Path file, AccountId dm, AccountId keeper) {
        return bring(file, dm, Happening.CAMPAIGN_RECOVERED, keeper);
    }

    private CampaignId bring(Path file, AccountId dm, Happening what, AccountId asked) {
        try (var opened = open(file)) {
            var campaign = bring(opened, dm, whoComesBack(opened.about(), dm));
            logbook.write(Line.in(campaign, what, asked));
            return campaign;
        }
    }

    private CampaignId bring(Opened opened, AccountId dm, Set<AccountId> players) {
        try {
            var planted =
                    rows.plant(rows.modernised(opened.rows(), opened.about().schema()), dm, players);
            for (var image : planted.images()) {
                copy(opened, image);
            }
            images.check(
                    planted.images().stream().map(image -> image.now().id()).toList());
            readers.forEach(module -> module.readAll(planted.campaign(), dm));
            return planted.campaign();
        } catch (RefusedException refusal) {
            LOG.log(Level.WARNING, "A campaign that has come in a file is not good", refusal);
            // Whatever a module says about it, for whoever brings it the file is not good.
            throw refusal.reason() instanceof ArchiveProblem
                    ? refusal
                    : new RefusedException(ArchiveProblem.FILE_NOT_VALID, refusal);
        } catch (RuntimeException | IOException nonsense) {
            LOG.log(Level.WARNING, "A campaign that has come in a file makes no sense", nonsense);
            // Nobody knows what somebody can have written in it, and in how many ways it can make no sense.
            throw new RefusedException(ArchiveProblem.FILE_NOT_VALID, nonsense);
        }
    }

    private void copy(Opened opened, Moved image) throws IOException {
        for (var part : images.partsOf(image.before())) {
            try (var content = opened.image(image.before(), part)) {
                images.write(image.now(), part, content);
            }
        }
    }

    private Opened open(Path file) {
        var opened = files.open(file);
        if (opened.about().schema() > rows.schema()) {
            opened.close();
            throw new RefusedException(ArchiveProblem.FILE_TOO_NEW);
        }
        return opened;
    }

    /** A file that somebody has written by hand cannot put anybody in a campaign. */
    private Set<AccountId> whoComesBack(SavedCampaign about, AccountId who) {
        if (!about.genuine()) {
            return Set.of();
        }
        var others = about.people().stream()
                .filter(person -> !person.dm())
                .map(Person::account)
                .filter(account -> !account.equals(who))
                .collect(Collectors.toSet());
        return accounts.namesOf(others).keySet();
    }
}
