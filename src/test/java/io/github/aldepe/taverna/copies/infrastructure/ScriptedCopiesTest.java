package io.github.aldepe.taverna.copies.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.copies.application.CopyMakerPort.CopyFailedException;
import io.github.aldepe.taverna.copies.domain.CopyReason;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import tools.jackson.databind.json.JsonMapper;

/** The real script needs Windows and Docker, and scripts/smoke-test.ps1 is who tries it. Here there is a small program. */
class ScriptedCopiesTest {

    @TempDir
    Path folder;

    private static final class Nowhere implements JdbcConnectionDetails {

        @Override
        public String getUsername() {
            return "taverna_server";
        }

        @Override
        public String getPassword() {
            return "";
        }

        @Override
        public String getJdbcUrl() {
            return "jdbc:postgresql://127.0.0.1:1/taverna?connectTimeout=1";
        }
    }

    /** A program in Java, because it is the only language that every computer with these tests has. */
    private ScriptedCopies that(String does) throws IOException {
        var program = folder.resolve("Script.java");
        Files.writeString(program, """
                import java.nio.charset.StandardCharsets;

                class Script {
                    static void say(String text) {
                        var bytes = (text + "\\n").getBytes(StandardCharsets.UTF_8);
                        System.out.write(bytes, 0, bytes.length);
                        System.out.flush();
                    }

                    public static void main(String[] arguments) {
                        var asked = String.join(" ", arguments);
                        %s
                    }
                }
                """.formatted(does));
        var java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        return new ScriptedCopies(List.of(java, program.toString()), new Nowhere(), JsonMapper.shared());
    }

    @Test
    void theLastLineSaysHowItWent() throws Exception {
        var copies = that("""
                say("- Making a copy");
                say("{\\"id\\":\\"2026-12-31-205801\\",\\"away\\":false,\\"problem\\":\\"No está: " + asked + "\\"}");
                """);

        assertThat(copies.make(CopyReason.EVENING, false)).isEqualTo("No está: -Reason EVENING -Json");
        assertThat(copies.make(CopyReason.LONG, true)).isEqualTo("No está: -Reason LONG -Json -Quick");
    }

    @Test
    void whenItFailsItSaysWhy() throws Exception {
        var copies = that("""
                say("Docker does not answer.");
                say("");
                System.exit(1);
                """);

        assertThatExceptionOfType(CopyFailedException.class)
                .isThrownBy(() -> copies.make(CopyReason.DAY, false))
                .withMessage("Docker does not answer.");
        assertThatExceptionOfType(CopyFailedException.class).isThrownBy(copies::sendAway);
    }

    @Test
    void whatNobodyUnderstandsIsAProblemToo() throws Exception {
        assertThatExceptionOfType(CopyFailedException.class)
                .isThrownBy(() -> that("say(\"All right\");").make(CopyReason.DAY, false));
        assertThatExceptionOfType(CopyFailedException.class)
                .isThrownBy(() -> new ScriptedCopies(
                                List.of(folder.resolve("nothing").toString()), new Nowhere(), JsonMapper.shared())
                        .make(CopyReason.DAY, false));
    }

    @Test
    void aCopyThatCannotBeReadIsClosedAgain() throws Exception {
        var asked = folder.resolve("asked.txt");
        var copies = that("""
                try {
                    java.nio.file.Files.writeString(java.nio.file.Path.of("%s"), asked + ";",
                            java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
                } catch (java.io.IOException error) {
                    System.exit(2);
                }
                say("{\\"id\\":\\"then\\",\\"away\\":true,\\"problem\\":\\"\\",\\"database\\":\\"taverna_copy\\",\\"images\\":\\"x\\"}");
                """.formatted(asked.toString().replace('\\', '/')));

        assertThatExceptionOfType(CopyFailedException.class)
                .isThrownBy(() -> copies.open("then", it -> it))
                .withMessageStartingWith("The copy could not be read");
        assertThat(asked).hasContent("-Open then -Json;-Close -Json;");
    }
}
