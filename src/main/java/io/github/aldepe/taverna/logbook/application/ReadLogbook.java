package io.github.aldepe.taverna.logbook.application;

import io.github.aldepe.taverna.identity.Keeper;
import io.github.aldepe.taverna.logbook.domain.Written;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.OptionalLong;

/** Who has come in and what has been deleted. Only for whoever looks after Taverna. */
@UseCase
public class ReadLogbook {

    private static final int AT_A_TIME = 40;

    private final Keeper keeper;
    private final LogbookPort logbook;

    public ReadLogbook(Keeper keeper, LogbookPort logbook) {
        this.keeper = keeper;
        this.logbook = logbook;
    }

    /** @param more whether there are older ones */
    public record Answer(List<Written> lines, boolean more) {}

    public Answer execute(AccountId who, OptionalLong before) {
        keeper.check(who);
        var lines = logbook.read(who, before, AT_A_TIME + 1);
        return new Answer(lines.stream().limit(AT_A_TIME).toList(), lines.size() > AT_A_TIME);
    }
}
