package io.github.aldepe.taverna.failures.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class MishapTest {

    private static final String TRACE = """
            java.lang.IllegalStateException
            at io.github.aldepe.taverna.images.KeepImages.keep(KeepImages.java:41)
            at io.github.aldepe.taverna.images.ImageController.add(ImageController.java:102)
            """;

    private static Mishap of(String doing, String message, String trace) {
        return new Mishap(Side.SERVER, doing, message, trace, "", Optional.empty());
    }

    @Test
    void theSameFailureIsTheSameWhateverItSays() {
        var first = of("POST /images", "Campaign 5b2f7b1e-6a0c-4a52-8df2-0d7e1c1c2f11 is broken", TRACE);
        var second = of("POST /images", "Campaign 0d7e1c1c-2f11-4a52-8df2-5b2f7b1e6a0c is broken", TRACE);
        var inAnotherVersion = of("POST /images", "Another", TRACE.replace(":41", ":44"));

        assertThat(first.fingerprint())
                .isEqualTo(second.fingerprint())
                .isEqualTo(inAnotherVersion.fingerprint())
                .hasSize(64);
    }

    @Test
    void somewhereElseItIsAnotherOne() {
        assertThat(of("POST /images", "Broken", TRACE).fingerprint())
                .isNotEqualTo(of("GET /images", "Broken", TRACE).fingerprint())
                .isNotEqualTo(of("POST /images", "Broken", TRACE.replace("KeepImages", "NewImages"))
                        .fingerprint());
    }

    @Test
    void withoutATraceItIsWhatItSays() {
        assertThat(of("/mesa", "x is not a function", "").fingerprint())
                .isEqualTo(of("/mesa", "x is not a function", " ").fingerprint())
                .isNotEqualTo(of("/mesa", "y is not a function", "").fingerprint());
    }

    @Test
    void whatDoesNotFitIsCut() {
        var mishap =
                new Mishap(Side.BROWSER, "d".repeat(300), "m\0".repeat(900), "t".repeat(9000), null, Optional.empty());

        assertThat(mishap.doing()).hasSize(Mishap.LONGEST_DOING).endsWith("d…");
        assertThat(mishap.message()).hasSize(Mishap.LONGEST_MESSAGE).doesNotContain("\0");
        assertThat(mishap.trace()).hasSize(Mishap.LONGEST_TRACE);
        assertThat(mishap.browser()).isEmpty();
    }

    @Test
    void aCodeCanBeReadAloud() {
        assertThat(IntStream.range(0, 200).mapToObj(i -> Failure.newCode()))
                .allMatch(code -> code.matches("[CDFGHJKLMNPQRTVWXYZ23479]{4}"));
    }
}
