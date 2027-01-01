package io.github.aldepe.taverna.copies.infrastructure.disk;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.copies.domain.Copy;
import io.github.aldepe.taverna.copies.domain.CopyReason;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class DiskCopiesTest {

    /** As scripts/copies.ps1 writes it. */
    private static final String ABOUT = """
            {
                "id":  "%1$s",
                "madeAt":  "%1$sT20:58:01Z",
                "reason":  "EVENING",
                "tried":  true,
                "schema":  18,
                "mark":  "4711",
                "code":  "taverna-api 7b06a84, taverna-web 3af2a9c",
                "bytes":  814234,
                "images":  1,
                "campaigns":  [{ "id":  "5b2f7b1e-6a0c-4a52-8df2-0d7e1c1c2f11", "name":  "La sombra del faro", "dm":  "Nerea" }]
            }
            """;

    @TempDir
    Path folder;

    private Path here;
    private Path away;
    private DiskCopies copies;

    @BeforeEach
    void twoPlaces() {
        here = folder.resolve("copies");
        away = folder.resolve("cloud");
        copies = new DiskCopies(here.toString(), away.toString(), JsonMapper.shared());
    }

    private static void write(Path place, String id, String... images) throws IOException {
        var copy = Files.createDirectories(place.resolve(id));
        Files.writeString(copy.resolve("copy.json"), ABOUT.formatted(id));
        Files.writeString(copy.resolve("images.txt"), String.join("\r\n", images) + "\r\n");
        for (var image : images) {
            var file = place.resolve("images").resolve(image);
            Files.createDirectories(file.getParent());
            Files.writeString(file, image);
        }
    }

    @Test
    void aCopyCanBeInOnePlaceOrInBoth() throws IOException {
        write(here, "2026-12-30", "a/1");
        write(here, "2026-12-31", "a/1");
        write(away, "2026-12-30", "a/1");
        write(away, "2026-12-01", "a/1");

        assertThat(copies.all()).extracting(Copy::id).containsExactly("2026-12-31", "2026-12-30", "2026-12-01");
        assertThat(copies.all()).extracting(Copy::here).containsExactly(true, true, false);
        assertThat(copies.all()).extracting(Copy::away).containsExactly(false, true, true);
        var last = copies.all().getFirst();
        assertThat(last.reason()).isEqualTo(CopyReason.EVENING);
        assertThat(last.mark()).isEqualTo("4711");
        assertThat(last.bytes()).isEqualTo(814_234);
        assertThat(last.campaigns()).extracting(Copy.CopiedCampaign::name).containsExactly("La sombra del faro");
    }

    @Test
    void whatWasNotFinishedDoesNotCount() throws IOException {
        write(here, "2026-12-31.part", "a/1");
        Files.createDirectories(here.resolve("2026-12-30"));
        Files.createDirectories(here.resolve("2026-12-29"));
        Files.writeString(here.resolve("2026-12-29").resolve("copy.json"), "{ half of it");

        assertThat(copies.all()).isEmpty();
    }

    @Test
    void withoutTheFoldersThereIsNothing() {
        assertThat(copies.all()).isEmpty();
        assertThat(copies.otherPlace()).contains(away.toString());
        assertThat(new DiskCopies("", "", JsonMapper.shared()).all()).isEmpty();
        assertThat(new DiskCopies("", "", JsonMapper.shared()).otherPlace()).isEmpty();
    }

    @Test
    void anImageStaysAsLongAsSomeCopyNeedsIt() throws IOException {
        for (var place : new Path[] {here, away}) {
            write(place, "2026-12-30", "a/old", "a/both");
            write(place, "2026-12-31", "a/both", "a/new");
        }

        copies.forget(copies.all().stream()
                .filter(copy -> copy.id().equals("2026-12-30"))
                .toList());

        assertThat(copies.all()).extracting(Copy::id).containsExactly("2026-12-31");
        for (var place : new Path[] {here, away}) {
            assertThat(place.resolve("2026-12-30")).doesNotExist();
            assertThat(place.resolve("images/a/old")).doesNotExist();
            assertThat(place.resolve("images/a/both")).exists();
            assertThat(place.resolve("images/a/new")).exists();
        }
    }
}
