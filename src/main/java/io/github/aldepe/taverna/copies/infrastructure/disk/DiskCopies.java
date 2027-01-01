package io.github.aldepe.taverna.copies.infrastructure.disk;

import io.github.aldepe.taverna.copies.application.CopyShelfPort;
import io.github.aldepe.taverna.copies.domain.Copy;
import io.github.aldepe.taverna.copies.domain.Copy.CopiedCampaign;
import io.github.aldepe.taverna.copies.domain.CopyReason;
import io.github.aldepe.taverna.shared.CampaignId;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads what scripts/copies.ps1 writes. Each copy is a folder, and all of them share the images, which are in another one
 * next to them.
 */
@Component
class DiskCopies implements CopyShelfPort {

    private static final Logger LOG = LoggerFactory.getLogger(DiskCopies.class);

    private static final String ABOUT = "copy.json";
    private static final String IMAGES = "images";
    private static final String LIST_OF_IMAGES = "images.txt";

    /** Only what is needed from {@link #ABOUT}. */
    record AboutCopy(
            Instant madeAt, CopyReason reason, boolean tried, String mark, long bytes, List<AboutCampaign> campaigns) {}

    record AboutCampaign(UUID id, String name, String dm) {}

    private final Path here;
    private final Optional<Path> away;
    private final JsonMapper mapper;

    DiskCopies(
            @Value("${taverna.copies.dir:}") String here,
            @Value("${taverna.copies.away:}") String away,
            JsonMapper mapper) {
        this.here = here.isBlank() ? null : Path.of(here);
        this.away = away.isBlank() ? Optional.empty() : Optional.of(Path.of(away));
        this.mapper = mapper;
    }

    @Override
    public Optional<String> otherPlace() {
        return away.map(Path::toString);
    }

    @Override
    public List<Copy> all() {
        var inThisPc = read(Optional.ofNullable(here));
        var inTheOther = read(away);
        return Stream.concat(inThisPc.keySet().stream(), inTheOther.keySet().stream())
                .distinct()
                .map(id -> {
                    var about = inThisPc.getOrDefault(id, inTheOther.get(id));
                    return new Copy(
                            id,
                            about.madeAt(),
                            about.reason(),
                            about.tried(),
                            about.mark(),
                            about.bytes(),
                            about.campaigns().stream()
                                    .map(it -> new CopiedCampaign(new CampaignId(it.id()), it.name(), it.dm()))
                                    .toList(),
                            inThisPc.containsKey(id),
                            inTheOther.containsKey(id));
                })
                .sorted(Comparator.comparing(Copy::madeAt).reversed())
                .toList();
    }

    private Map<String, AboutCopy> read(Optional<Path> place) {
        var found = new TreeMap<String, AboutCopy>();
        for (var folder : foldersIn(place)) {
            var about = folder.resolve(ABOUT);
            // Without it, the copy was never finished.
            if (Files.isRegularFile(about)) {
                try {
                    found.put(nameOf(folder), mapper.readValue(about.toFile(), AboutCopy.class));
                } catch (JacksonException error) {
                    LOG.warn("Nobody understands {}: {}", about, error.toString());
                }
            }
        }
        return found;
    }

    private static String nameOf(Path folder) {
        return String.valueOf(folder.getFileName());
    }

    /** The other place may be a disk that is not connected now. */
    private static List<Path> foldersIn(Optional<Path> place) {
        if (place.filter(Files::isDirectory).isEmpty()) {
            return List.of();
        }
        try (var all = Files.list(place.get())) {
            return all.filter(Files::isDirectory)
                    .filter(folder -> !nameOf(folder).endsWith(".part"))
                    .filter(folder -> !nameOf(folder).equals(IMAGES))
                    .toList();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @Override
    public void forget(List<Copy> copies) {
        if (copies.isEmpty()) {
            return;
        }
        for (var place : Stream.concat(Stream.ofNullable(here), away.stream())
                .filter(Files::isDirectory)
                .toList()) {
            try {
                for (var copy : copies) {
                    FileSystemUtils.deleteRecursively(place.resolve(copy.id()));
                }
                sweep(place);
            } catch (IOException error) {
                LOG.warn("Some copies that are not needed any more are still in {}", place, error);
            }
        }
    }

    /** Deletes the images that are not in any of the copies that are left. */
    private static void sweep(Path place) throws IOException {
        var images = place.resolve(IMAGES);
        if (!Files.isDirectory(images)) {
            return;
        }
        var needed = new HashSet<Path>();
        for (var folder : foldersIn(Optional.of(place))) {
            var list = folder.resolve(LIST_OF_IMAGES);
            if (Files.isRegularFile(folder.resolve(ABOUT)) && Files.isRegularFile(list)) {
                Files.readAllLines(list).stream().map(images::resolve).forEach(needed::add);
            }
        }
        List<Path> spare;
        try (var all = Files.walk(images)) {
            spare = all.filter(Files::isRegularFile)
                    .filter(file -> !needed.contains(file))
                    .toList();
        }
        for (var file : spare) {
            Files.deleteIfExists(file);
        }
    }
}
