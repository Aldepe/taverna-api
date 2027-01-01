package io.github.aldepe.taverna.failures.infrastructure.log;

import io.github.aldepe.taverna.failures.application.WriteFailure;
import io.github.aldepe.taverna.failures.domain.Failure;
import io.github.aldepe.taverna.failures.domain.Mishap;
import io.github.aldepe.taverna.failures.domain.Side;
import io.github.aldepe.taverna.platform.FailureBook;
import io.github.aldepe.taverna.shared.AccountId;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** The failures of the server. Each one also goes to the log, with its code, in case the database is what has failed. */
@Component
class WrittenFailures implements FailureBook {

    private static final Logger LOG = LoggerFactory.getLogger(WrittenFailures.class);

    private static final String OUR_CODE = "at io.github.aldepe.taverna.";

    private final WriteFailure writeFailure;

    WrittenFailures(WriteFailure writeFailure) {
        this.writeFailure = writeFailure;
    }

    @Override
    public String write(String doing, Throwable error, Optional<AccountId> who) {
        var code = codeOf(doing, error, who);
        LOG.error("{} has failed. Its code is {}", doing, code, error);
        return code;
    }

    private String codeOf(String doing, Throwable error, Optional<AccountId> who) {
        try {
            return writeFailure.execute(new Mishap(Side.SERVER, doing, messageOf(error), traceOf(error), "", who));
        } catch (RuntimeException alsoThis) {
            LOG.warn("A failure is only in the log, because it could not be saved: {}", alsoThis.toString());
            return Failure.newCode();
        }
    }

    /** What went wrong in the first place, and not everybody who has passed it on. */
    private static Throwable originOf(Throwable error) {
        var origin = error;
        while (origin.getCause() != null && origin.getCause() != origin) {
            origin = origin.getCause();
        }
        return origin;
    }

    private static String messageOf(Throwable error) {
        return originOf(error).toString();
    }

    /** First the lines of Taverna, which are the ones that say where to look, and then the rest. */
    private static String traceOf(Throwable error) {
        var origin = originOf(error);
        var written = new StringWriter();
        origin.printStackTrace(new PrintWriter(written));
        var lines = written.toString().lines().skip(1).map(String::strip).toList();
        var ours = lines.stream().filter(line -> line.startsWith(OUR_CODE)).limit(5);
        return origin.getClass().getName()
                + "\n"
                + Stream.concat(ours, lines.stream().limit(40)).collect(Collectors.joining("\n"));
    }
}
