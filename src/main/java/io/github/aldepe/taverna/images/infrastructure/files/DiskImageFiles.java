package io.github.aldepe.taverna.images.infrastructure.files;

import io.github.aldepe.taverna.images.application.ImageFilesPort;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.Shelf;
import io.github.aldepe.taverna.images.domain.Shelf.OfAccount;
import io.github.aldepe.taverna.images.domain.Shelf.OfCampaign;
import io.github.aldepe.taverna.platform.WithTransaction;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;

/** A folder for each campaign, and one for each person who has some of their own. The names are identifiers, so nothing that somebody writes ends up in a path. */
@Component
final class DiskImageFiles implements ImageFilesPort {

    private static final Logger LOG = LoggerFactory.getLogger(DiskImageFiles.class);

    private final Path root;

    DiskImageFiles(@Value("${taverna.images-dir}") Path root) throws IOException {
        this.root = Files.createDirectories(root.toAbsolutePath());
    }

    /** First with another name, so that nobody ever finds half an image. */
    @Override
    public void save(Image image, Version version, byte[] content) {
        var file = fileOf(image, version);
        WithTransaction.ifItFails(() -> deleteQuietly(file));
        try {
            Files.createDirectories(folderOf(image.shelf()));
            var unfinished = file.resolveSibling(file.getFileName() + ".part");
            Files.write(unfinished, content);
            Files.move(unfinished, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException error) {
            throw new UncheckedIOException("The image could not be saved in " + root, error);
        }
    }

    @Override
    public InputStream open(Image image, Version version) {
        try {
            return Files.newInputStream(fileOf(image, version));
        } catch (NoSuchFileException missing) {
            throw new UncheckedIOException("The database knows an image that is not in the folder", missing);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @Override
    public void delete(Image image) {
        WithTransaction.afterCommit(() -> {
            for (var version : Version.values()) {
                deleteQuietly(fileOf(image, version));
            }
        });
    }

    @Override
    public void deleteAll(Shelf shelf) {
        WithTransaction.afterCommit(() -> {
            try {
                FileSystemUtils.deleteRecursively(folderOf(shelf));
            } catch (IOException error) {
                LOG.warn("Some images that nobody uses are still in {}", folderOf(shelf), error);
            }
        });
    }

    /** What had to happen has already happened, and a file without an owner only takes up space. */
    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException error) {
            LOG.warn("An image that nobody uses is still in {}", file, error);
        }
    }

    private Path folderOf(Shelf shelf) {
        return root.resolve(
                switch (shelf) {
                    case OfCampaign(var campaign) -> campaign.toString();
                    case OfAccount(var account) -> "of-" + account;
                });
    }

    private Path fileOf(Image image, Version version) {
        return folderOf(image.shelf()).resolve(image.id() + (version == Version.SMALL ? "-small" : ""));
    }
}
