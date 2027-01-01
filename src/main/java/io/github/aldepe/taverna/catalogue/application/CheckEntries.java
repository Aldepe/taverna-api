package io.github.aldepe.taverna.catalogue.application;

import static io.github.aldepe.taverna.archive.CampaignReader.mustFit;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Question;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** The monsters and the rest of what the DM had written for a campaign, when it has come in a file. */
@UseCase
public class CheckEntries implements CampaignReader {

    private static final Question ALL_OF_THEIRS = new Question(
            List.of(),
            EnumSet.allOf(EntryKind.class),
            Set.of(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            true,
            Question.MOST);

    private final ReadCatalogue readCatalogue;
    private final EntryRepositoryPort entries;

    CheckEntries(ReadCatalogue readCatalogue, EntryRepositoryPort entries) {
        this.readCatalogue = readCatalogue;
        this.entries = entries;
    }

    @Override
    public void readAll(CampaignId campaign, AccountId dm) {
        mustFit(entries.countOf(dm), WriteEntries.MOST, CatalogueProblem.TOO_MANY_ENTRIES);
        readCatalogue.look(campaign, dm, ALL_OF_THEIRS);
    }
}
