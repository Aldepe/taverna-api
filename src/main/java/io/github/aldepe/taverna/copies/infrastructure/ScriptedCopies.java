package io.github.aldepe.taverna.copies.infrastructure;

import io.github.aldepe.taverna.copies.application.CopyMakerPort;
import io.github.aldepe.taverna.copies.domain.CopyReason;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * The script that makes the copies, which is the same one for the server and for a double click. It is who knows where the
 * database is.
 */
@Component
@ConditionalOnExpression("!'${taverna.copies.script:}'.isBlank()")
class ScriptedCopies implements CopyMakerPort {

    private static final List<String> POWERSHELL =
            List.of("powershell.exe", "-NoProfile", "-ExecutionPolicy", "RemoteSigned", "-File");
    private static final Duration PATIENCE = Duration.ofMinutes(30);
    private static final int LONGEST_REASON = 300;

    /** The last line of what the script says. */
    record Said(String id, boolean away, String problem, String database, String images) {}

    /** The databases are next to each other, and only the last part of the address changes. */
    private static final Pattern DATABASE = Pattern.compile("(jdbc:postgresql://[^/]+/)[^?]+");

    private final List<String> command;
    private final JdbcConnectionDetails connection;
    private final JsonMapper mapper;

    @Autowired
    ScriptedCopies(
            @Value("${taverna.copies.script}") Path script, JdbcConnectionDetails connection, JsonMapper mapper) {
        this(commandOf(script), connection, mapper);
    }

    ScriptedCopies(List<String> command, JdbcConnectionDetails connection, JsonMapper mapper) {
        this.command = List.copyOf(command);
        this.connection = connection;
        this.mapper = mapper;
    }

    private static List<String> commandOf(Path script) {
        var all = new ArrayList<>(POWERSHELL);
        all.add(script.toString());
        return all;
    }

    @Override
    public String make(CopyReason reason, boolean quick) throws CopyFailedException {
        return run(quick
                        ? List.of("-Reason", reason.name(), "-Json", "-Quick")
                        : List.of("-Reason", reason.name(), "-Json"))
                .problem();
    }

    @Override
    public void sendAway() throws CopyFailedException {
        var problem = run(List.of("-OnlySend", "-Json")).problem();
        if (!problem.isEmpty()) {
            throw new CopyFailedException(problem);
        }
    }

    @Override
    public <T> T open(String copy, Function<OpenCopy, T> work) throws CopyFailedException {
        var said = run(List.of("-Open", copy, "-Json"));
        try {
            var url = DATABASE.matcher(connection.getJdbcUrl()).replaceFirst("$1" + said.database());
            try (var database = DriverManager.getConnection(url, connection.getUsername(), connection.getPassword())) {
                return work.apply(new OpenCopy(database, Path.of(said.images())));
            }
        } catch (SQLException error) {
            throw new CopyFailedException("The copy could not be read: " + error.getMessage(), error);
        } finally {
            run(List.of("-Close", "-Json"));
        }
    }

    private Said run(List<String> arguments) throws CopyFailedException {
        Path output = null;
        try {
            // Into a file, because somebody would have to go on reading a pipe while it works.
            output = Files.createTempFile("taverna-copy", ".txt");
            var whole = new ArrayList<>(command);
            whole.addAll(arguments);
            var script = new ProcessBuilder(whole)
                    .redirectErrorStream(true)
                    .redirectOutput(output.toFile())
                    .start();
            script.getOutputStream().close();
            if (!script.waitFor(PATIENCE.toMinutes(), TimeUnit.MINUTES)) {
                script.descendants().forEach(ProcessHandle::destroyForcibly);
                script.destroyForcibly();
                throw new CopyFailedException("It has taken more than " + PATIENCE.toMinutes() + " minutes.");
            }
            var said = new String(Files.readAllBytes(output), StandardCharsets.UTF_8).strip();
            if (script.exitValue() != 0) {
                throw new CopyFailedException(ending(said));
            }
            return mapper.readValue(ending(said), Said.class);
        } catch (IOException | JacksonException error) {
            throw new CopyFailedException("The script of the copies did not work: " + error.getMessage(), error);
        } catch (InterruptedException closing) {
            Thread.currentThread().interrupt();
            throw new CopyFailedException("Taverna was closing.", closing);
        } finally {
            deleteQuietly(output);
        }
    }

    private static String ending(String said) {
        var last = said.lines().filter(line -> !line.isBlank()).reduce((before, line) -> line);
        return last.map(line -> line.substring(0, Math.min(line.length(), LONGEST_REASON)))
                .orElse("It did not say why.");
    }

    private static void deleteQuietly(Path file) {
        try {
            if (file != null) {
                Files.deleteIfExists(file);
            }
        } catch (IOException stillOpen) {
            file.toFile().deleteOnExit();
        }
    }
}
