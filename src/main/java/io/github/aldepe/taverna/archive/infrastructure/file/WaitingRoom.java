package io.github.aldepe.taverna.archive.infrastructure.file;

import io.github.aldepe.taverna.archive.application.WaitingRoomPort;
import io.github.aldepe.taverna.archive.domain.ArchiveProblem;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

/** A folder for each person, with the file that is waiting for them. */
@Component
final class WaitingRoom implements WaitingRoomPort {

    private static final Logger LOG = LoggerFactory.getLogger(WaitingRoom.class);

    /** What the database, the images and the copies need to go on. */
    private static final long LEFT_FREE = DataSize.ofGigabytes(2).toBytes();

    private static final int STEP = 64 * 1024;
    private static final long BYTES_BETWEEN_LOOKS = DataSize.ofMegabytes(64).toBytes();

    private final Path root;
    private final long most;

    WaitingRoom(
            @Value("${taverna.campaign-files.dir}") Path root, @Value("${taverna.campaign-files.most}") DataSize most)
            throws IOException {
        this.root = Files.createDirectories(root.toAbsolutePath());
        this.most = most.toBytes();
    }

    @Override
    public <T> T make(AccountId who, UUID file, Function<Path, T> writing) {
        var unfinished = clear(who).resolve(file + ".part");
        try {
            var result = writing.apply(unfinished);
            Files.move(unfinished, pathOf(who, file), StandardCopyOption.ATOMIC_MOVE);
            return result;
        } catch (IOException error) {
            throw new UncheckedIOException("The file could not be left in " + root, error);
        } finally {
            deleteQuietly(unfinished);
        }
    }

    @Override
    public void receive(AccountId who, UUID file, InputStream content) {
        make(who, file, path -> {
            try (var out = Files.newOutputStream(path)) {
                mustHaveRoomFor(0);
                var step = new byte[STEP];
                var bytes = 0L;
                for (var some = content.read(step); some >= 0; some = content.read(step)) {
                    out.write(step, 0, some);
                    if ((bytes + some) / BYTES_BETWEEN_LOOKS > bytes / BYTES_BETWEEN_LOOKS) {
                        mustHaveRoomFor(0);
                    }
                    bytes += some;
                    if (bytes > most) {
                        throw new RefusedException(ArchiveProblem.FILE_TOO_BIG);
                    }
                }
                return bytes;
            } catch (IOException error) {
                throw new UncheckedIOException("What somebody was sending has not arrived whole", error);
            }
        });
    }

    @Override
    public Optional<Waiting> find(AccountId who, UUID file) {
        var path = pathOf(who, file);
        try {
            return Files.isRegularFile(path) ? Optional.of(new Waiting(path, Files.size(path))) : Optional.empty();
        } catch (IOException gone) {
            return Optional.empty();
        }
    }

    @Override
    public void forget(AccountId who, UUID file) {
        deleteQuietly(pathOf(who, file));
    }

    @Override
    public void forgetTheOnesBefore(Instant when) {
        try (Stream<Path> all = Files.walk(root, 2)) {
            all.filter(Files::isRegularFile).filter(it -> isBefore(it, when)).forEach(WaitingRoom::deleteQuietly);
        } catch (IOException | UncheckedIOException error) {
            LOG.warn("There are old files in {}", root, error);
        }
    }

    private static boolean isBefore(Path file, Instant when) {
        try {
            return Files.getLastModifiedTime(file).toInstant().isBefore(when);
        } catch (IOException gone) {
            return false;
        }
    }

    @Override
    public void mustHaveRoomFor(long bytes) {
        try {
            if (Files.getFileStore(root).getUsableSpace() - bytes < LEFT_FREE) {
                throw new RefusedException(ArchiveProblem.NO_ROOM);
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    /** The names are identifiers, so nothing that somebody writes ends up in a path. */
    private Path pathOf(AccountId who, UUID file) {
        return root.resolve(who.toString()).resolve(file.toString());
    }

    /** If somebody is still downloading what there was, Windows lets it go when they finish. */
    private Path clear(AccountId who) {
        var folder = root.resolve(who.toString());
        try {
            Files.createDirectories(folder);
        } catch (IOException error) {
            throw new UncheckedIOException("There is no place for a file in " + folder, error);
        }
        try (Stream<Path> before = Files.list(folder)) {
            before.forEach(WaitingRoom::deleteQuietly);
        } catch (IOException error) {
            LOG.warn("There are old files in {}", folder, error);
        }
        return folder;
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException error) {
            LOG.warn("A file that nobody wants is still in {}", file, error);
        }
    }
}
