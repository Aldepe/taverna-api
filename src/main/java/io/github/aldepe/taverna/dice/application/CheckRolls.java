package io.github.aldepe.taverna.dice.application;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Instant;

/** The rolls of a campaign that has come in a file, from the last one to the first one. */
@UseCase
public class CheckRolls implements CampaignReader {

    /** Later than any roll, and still a date for the database. */
    private static final Instant THE_END = Instant.parse("9999-01-01T00:00:00Z");

    private final ReadRolls readRolls;

    CheckRolls(ReadRolls readRolls) {
        this.readRolls = readRolls;
    }

    @Override
    public void readAll(CampaignId campaign, AccountId dm) {
        var before = THE_END;
        while (true) {
            var some = readRolls.last(campaign, dm, before, ReadRolls.MOST);
            if (some.isEmpty()) {
                return;
            }
            before = some.getLast().heading().at();
        }
    }
}
