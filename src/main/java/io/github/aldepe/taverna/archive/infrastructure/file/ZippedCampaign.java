package io.github.aldepe.taverna.archive.infrastructure.file;

import io.github.aldepe.taverna.archive.application.CampaignFilePort;
import io.github.aldepe.taverna.archive.domain.ArchiveProblem;
import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.archive.domain.SavedCampaign;
import io.github.aldepe.taverna.archive.domain.SavedCampaign.Contents;
import io.github.aldepe.taverna.archive.domain.SavedCampaign.Person;
import io.github.aldepe.taverna.images.ImageFiles;
import io.github.aldepe.taverna.images.ImageFiles.Stored;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.json.JsonMapper;

/**
 * A file with a campaign is a ZIP: what it is, its rows and its images. What it is also says what all the rest looks like,
 * so that nothing in it can change without being noticed.
 */
@Component
class ZippedCampaign implements CampaignFilePort {

    private static final String FORMAT = "taverna-campaign-1";
    private static final String ABOUT = "taverna.json";
    private static final String SEAL = "seal";
    private static final String ROWS = "rows.json";
    private static final String IMAGES = "images/";

    /** More than anybody could write in years, and a limit for whoever wants to fill the memory. */
    private static final int MOST_ROWS_BYTES = 48 * 1024 * 1024;

    private static final int MOST_ABOUT_BYTES = 8 * 1024 * 1024;
    private static final int MOST_IMAGE_BYTES = 20 * 1024 * 1024;
    private static final int MOST_SEAL_BYTES = 1024;
    private static final int MOST_LIST_BYTES = 16 * 1024 * 1024;

    private static final int MARK_OF_THE_END = 0x06054b50;
    private static final int SIZE_OF_THE_LIST = 12;
    private static final int SHORTEST_END = 22;
    private static final int LONGEST_END = SHORTEST_END + 0xffff;

    /** What is in {@link #ABOUT}. */
    record About(
            String format,
            String taverna,
            int schema,
            Instant savedAt,
            UUID campaign,
            String name,
            List<PersonRow> people,
            ContentsRow contents,
            Map<String, String> digests) {

        SavedCampaign toCampaign(boolean genuine) {
            return new SavedCampaign(
                    new CampaignId(campaign),
                    name,
                    taverna,
                    schema,
                    savedAt,
                    people.stream()
                            .map(it -> new Person(new AccountId(it.account()), it.name(), it.dm()))
                            .toList(),
                    new Contents(
                            contents.pages(),
                            contents.maps(),
                            contents.images(),
                            contents.characters(),
                            contents.ties(),
                            contents.notes()),
                    genuine);
        }
    }

    record PersonRow(UUID account, String name, boolean dm) {}

    record ContentsRow(int pages, int maps, int images, int characters, int ties, int notes) {}

    private final JsonMapper mapper;
    private final Seal seal;

    ZippedCampaign(JsonMapper mapper, Seal seal) {
        this.mapper = mapper;
        this.seal = seal;
    }

    @Override
    public void write(Path file, SavedCampaign campaign, Parcel rows, List<Stored> images, ImageFiles from) {
        var digests = new LinkedHashMap<String, String>();
        try (var zip = new ZipOutputStream(Files.newOutputStream(file))) {
            digests.put(ROWS, add(zip, ROWS, out -> writeRows(rows, out)));
            // The images are already as small as they can be.
            zip.setLevel(Deflater.NO_COMPRESSION);
            for (var image : images) {
                for (var part : from.partsOf(image)) {
                    var name = nameOf(image, part);
                    digests.put(name, add(zip, name, out -> {
                        try (var content = from.open(image, part)) {
                            content.transferTo(out);
                        }
                    }));
                }
            }
            zip.setLevel(Deflater.DEFAULT_COMPRESSION);
            var about = mapper.writeValueAsBytes(aboutOf(campaign, digests));
            add(zip, ABOUT, out -> out.write(about));
            add(zip, SEAL, out -> out.write(seal.of(about).getBytes(StandardCharsets.US_ASCII)));
        } catch (IOException error) {
            throw new UncheckedIOException("The campaign could not be saved in " + file, error);
        }
    }

    private static String nameOf(Stored image, String part) {
        return IMAGES + image.id() + (part.isEmpty() ? "" : "-" + part);
    }

    @FunctionalInterface
    private interface Writing {
        void to(OutputStream out) throws IOException;
    }

    /** Gives back what it looks like. */
    private static String add(ZipOutputStream zip, String name, Writing writing) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        var digest = sha256();
        writing.to(new DigestOutputStream(zip, digest));
        zip.closeEntry();
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Every Java has SHA-256", impossible);
        }
    }

    /** They are already JSON, so it is only a matter of putting them one behind another. */
    private void writeRows(Parcel rows, OutputStream out) throws IOException {
        var first = true;
        out.write('{');
        for (var table : rows.rows().entrySet()) {
            out.write(((first ? "" : ",\n") + mapper.writeValueAsString(table.getKey()) + ":[")
                    .getBytes(StandardCharsets.UTF_8));
            first = false;
            var separator = "\n";
            for (var row : table.getValue()) {
                out.write((separator + row).getBytes(StandardCharsets.UTF_8));
                separator = ",\n";
            }
            out.write(']');
        }
        out.write('}');
    }

    private static About aboutOf(SavedCampaign campaign, Map<String, String> digests) {
        var contents = campaign.contents();
        return new About(
                FORMAT,
                campaign.taverna(),
                campaign.schema(),
                campaign.savedAt(),
                campaign.campaign().value(),
                campaign.name(),
                campaign.people().stream()
                        .map(it -> new PersonRow(it.account().value(), it.name(), it.dm()))
                        .toList(),
                new ContentsRow(
                        contents.pages(),
                        contents.maps(),
                        contents.images(),
                        contents.characters(),
                        contents.ties(),
                        contents.notes()),
                digests);
    }

    /** Somebody can have written anything in it, and there are many ways to make no sense. */
    @Override
    public Opened open(Path file) {
        try {
            checkTheList(file);
            var zip = new ZipFile(file.toFile(), StandardCharsets.UTF_8);
            try {
                var about = read(zip, ABOUT, MOST_ABOUT_BYTES);
                var shown = read(zip, SEAL, MOST_SEAL_BYTES);
                var ours = seal.of(about).getBytes(StandardCharsets.US_ASCII);
                return new OpenedZip(zip, mapper.readValue(about, About.class), MessageDigest.isEqual(ours, shown));
            } catch (IOException | RuntimeException nonsense) {
                zip.close();
                throw nonsense;
            }
        } catch (RefusedException refusal) {
            throw refusal;
        } catch (IOException | RuntimeException nonsense) {
            throw new RefusedException(ArchiveProblem.FILE_NOT_VALID, nonsense);
        }
    }

    /**
     * Java reads the whole list of what is in a ZIP to open it. It is at the end, after a mark, and first of all it has to
     * be known how long it is.
     */
    private static void checkTheList(Path file) throws IOException {
        try (var all = FileChannel.open(file)) {
            var tail =
                    ByteBuffer.allocate((int) Math.min(all.size(), LONGEST_END)).order(ByteOrder.LITTLE_ENDIAN);
            var from = all.size() - tail.capacity();
            while (tail.hasRemaining() && all.read(tail, from + tail.position()) >= 0) {
                // The rest comes the next time.
            }
            var at = tail.capacity() - SHORTEST_END;
            while (at >= 0 && tail.getInt(at) != MARK_OF_THE_END) {
                at--;
            }
            if (at < 0) {
                throw new RefusedException(ArchiveProblem.FILE_NOT_VALID);
            }
            if (Integer.toUnsignedLong(tail.getInt(at + SIZE_OF_THE_LIST)) > MOST_LIST_BYTES) {
                throw new RefusedException(ArchiveProblem.FILE_TOO_BIG);
            }
        }
    }

    /** What a file says about its own size can be a lie, so it is counted. */
    private static byte[] read(ZipFile zip, String name, int most) throws IOException {
        var entry = zip.getEntry(name);
        if (entry == null) {
            throw new RefusedException(ArchiveProblem.FILE_NOT_VALID);
        }
        try (var in = zip.getInputStream(entry)) {
            var content = in.readNBytes(most + 1);
            if (content.length > most) {
                throw new RefusedException(ArchiveProblem.FILE_TOO_BIG);
            }
            return content;
        }
    }

    private final class OpenedZip implements Opened {

        private final ZipFile zip;
        private final Map<String, String> digests;
        private final SavedCampaign campaign;

        OpenedZip(ZipFile zip, About about, boolean genuine) {
            this.zip = zip;
            this.digests = Map.copyOf(about.digests());
            this.campaign = about.toCampaign(genuine);
            expect(FORMAT.equals(about.format())
                    && campaign.people().stream().filter(Person::dm).count() == 1);
        }

        @Override
        public SavedCampaign about() {
            return campaign;
        }

        @Override
        public Parcel rows() {
            var tables = new LinkedHashMap<String, List<String>>();
            try (var parser = mapper.createParser(content(ROWS, MOST_ROWS_BYTES))) {
                expect(parser.nextToken() == JsonToken.START_OBJECT);
                while (parser.nextToken() == JsonToken.PROPERTY_NAME) {
                    var table = parser.currentName();
                    var rows = new ArrayList<String>();
                    expect(parser.nextToken() == JsonToken.START_ARRAY);
                    while (parser.nextToken() == JsonToken.START_OBJECT) {
                        rows.add(parser.readValueAsTree().toString());
                    }
                    expect(parser.currentToken() == JsonToken.END_ARRAY && tables.put(table, rows) == null);
                }
            } catch (JacksonException | IOException nonsense) {
                throw new RefusedException(ArchiveProblem.FILE_NOT_VALID, nonsense);
            }
            return new Parcel(tables, List.of());
        }

        private static void expect(boolean what) {
            if (!what) {
                throw new RefusedException(ArchiveProblem.FILE_NOT_VALID);
            }
        }

        @Override
        public InputStream image(Stored image, String part) throws IOException {
            return new ByteArrayInputStream(content(nameOf(image, part), MOST_IMAGE_BYTES));
        }

        /** Only if it is what the file says that it is. */
        private byte[] content(String name, int most) throws IOException {
            var content = read(zip, name, most);
            var digest = HexFormat.of().formatHex(sha256().digest(content));
            expect(digest.equals(digests.get(name)));
            return content;
        }

        @Override
        public void close() {
            try {
                zip.close();
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        }
    }
}
