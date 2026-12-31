package io.github.aldepe.taverna.images.infrastructure.files;

import io.github.aldepe.taverna.images.ImageFiles;
import io.github.aldepe.taverna.images.application.CheckImage;
import io.github.aldepe.taverna.images.application.ImageFilesPort;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.Shelf;
import io.github.aldepe.taverna.images.domain.Shelf.OfAccount;
import io.github.aldepe.taverna.images.domain.Shelf.OfCampaign;
import io.github.aldepe.taverna.platform.WithTransaction;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;

/** The images are files. What is saved and deleted here ends like the transaction where it happens. */
@Component
final class DiskImageFiles implements ImageFilesPort, ImageFiles {

    private static final Logger LOG = LoggerFactory.getLogger(DiskImageFiles.class);

    private final ImageFolder folder;
    private final ObjectProvider<CheckImage> checkImage;

    @Autowired
    DiskImageFiles(@Value("${taverna.images-dir}") Path root, ObjectProvider<CheckImage> checkImage)
            throws IOException {
        this(new ImageFolder(Files.createDirectories(root.toAbsolutePath())), checkImage);
    }

    private DiskImageFiles(ImageFolder folder, ObjectProvider<CheckImage> checkImage) {
        this.folder = folder;
        this.checkImage = checkImage;
    }

    @Override
    public ImageFiles in(Path other) {
        return new DiskImageFiles(new ImageFolder(other), checkImage);
    }

    @Override
    public void save(Image image, Version version, byte[] content) {
        write(image.shelf(), image.id(), ImageFolder.partOf(version), new ByteArrayInputStream(content));
    }

    @Override
    public void savePiece(Image image, int column, int row, byte[] content) {
        write(image.shelf(), image.id(), ImageFolder.piece(column, row), new ByteArrayInputStream(content));
    }

    @Override
    public void write(Stored image, String part, InputStream content) {
        write(shelfOf(image), image.id(), part, content);
    }

    /** First with another name, so that nobody ever finds half an image. */
    private void write(Shelf shelf, ImageId image, String part, InputStream content) {
        var file = folder.file(shelf, image, part);
        WithTransaction.ifItFails(() -> {
            deleteQuietly(file);
            deleteIfEmpty(folder.of(shelf));
        });
        try {
            Files.createDirectories(folder.of(shelf));
            var unfinished = file.resolveSibling(file.getFileName() + ".part");
            Files.copy(content, unfinished, StandardCopyOption.REPLACE_EXISTING);
            Files.move(unfinished, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException error) {
            throw new UncheckedIOException("The image could not be saved in " + folder.root(), error);
        }
    }

    @Override
    public InputStream open(Image image, Version version) {
        try {
            return Files.newInputStream(folder.file(image.shelf(), image.id(), ImageFolder.partOf(version)));
        } catch (NoSuchFileException missing) {
            throw new UncheckedIOException("The database knows an image that is not in the folder", missing);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @Override
    public InputStream open(Stored image, String part) throws IOException {
        return Files.newInputStream(folder.file(shelfOf(image), image.id(), part));
    }

    @Override
    public byte[] readPiece(Image image, int column, int row) {
        try {
            return Files.readAllBytes(folder.file(image.shelf(), image.id(), ImageFolder.piece(column, row)));
        } catch (IOException error) {
            throw new UncheckedIOException("The database knows a piece that is not in the folder", error);
        }
    }

    @Override
    public void check(Collection<ImageId> images) {
        checkImage.getObject().execute(images);
    }

    @Override
    public List<String> partsOf(Stored image) {
        var parts = new ArrayList<>(List.of(ImageFolder.WHOLE));
        if (image.hasSmallOne()) {
            parts.add(ImageFolder.SMALL);
        }
        if (image.cut()) {
            parts.addAll(ImageFolder.pieces(image.width(), image.height()));
        }
        return parts;
    }

    @Override
    public void delete(Image image) {
        var spared = Spared.inThisTransaction();
        WithTransaction.afterCommit(() -> {
            if (!spared.has(image.id())) {
                deleteFiles(image.shelf(), image.id());
            }
        });
    }

    @Override
    public void deleteAll(Shelf shelf) {
        var spared = Spared.inThisTransaction();
        WithTransaction.afterCommit(() -> {
            if (!spared.has(shelf)) {
                deleteFolder(shelf);
            }
        });
    }

    @Override
    public void spare(Collection<ImageId> images) {
        Spared.inThisTransaction().add(images);
    }

    @Override
    public void spareAllOf(CampaignId campaign) {
        Spared.inThisTransaction().add(new OfCampaign(campaign));
    }

    @Override
    public void forget(Collection<Stored> images) {
        WithTransaction.afterCommit(() -> images.forEach(image -> deleteFiles(shelfOf(image), image.id())));
    }

    @Override
    public void forgetAllOf(CampaignId campaign) {
        WithTransaction.afterCommit(() -> deleteFolder(new OfCampaign(campaign)));
    }

    /** Whatever they are: the image, the small one and its pieces. */
    private void deleteFiles(Shelf shelf, ImageId image) {
        var where = folder.of(shelf);
        if (!Files.isDirectory(where)) {
            return;
        }
        try (Stream<Path> all = Files.list(where)) {
            all.filter(file -> String.valueOf(file.getFileName()).startsWith(image.toString()))
                    .forEach(DiskImageFiles::deleteQuietly);
        } catch (IOException error) {
            LOG.warn("An image that nobody uses is still in {}", where, error);
        }
    }

    private void deleteFolder(Shelf shelf) {
        try {
            FileSystemUtils.deleteRecursively(folder.of(shelf));
        } catch (IOException error) {
            LOG.warn("Some images that nobody uses are still in {}", folder.of(shelf), error);
        }
    }

    /** What had to happen has already happened, and a file without an owner only takes up space. */
    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException error) {
            LOG.warn("An image that nobody uses is still in {}", file, error);
        }
    }

    /** The first image of a campaign makes its folder, and if that did not go well, nobody else needs it. */
    private static void deleteIfEmpty(Path folder) {
        try {
            Files.deleteIfExists(folder);
        } catch (DirectoryNotEmptyException others) {
            LOG.debug("There are more images in {}", folder);
        } catch (IOException error) {
            LOG.warn("An empty folder is still in {}", folder, error);
        }
    }

    private static Shelf shelfOf(Stored image) {
        return image.campaign()
                .<Shelf>map(OfCampaign::new)
                .orElseGet(() -> new OfAccount(image.owner().orElseThrow()));
    }
}
