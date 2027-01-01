package io.github.aldepe.taverna.archive.infrastructure;

import io.github.aldepe.taverna.archive.domain.ArchiveProblem;
import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.shared.RefusedException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.function.BiConsumer;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.json.JsonMapper;

/**
 * Rows in one text: a JSON object with a list for each table. A campaign can have hundreds of thousands, so they are
 * written and read one by one, and nobody ever has all of that text in the memory.
 */
@Component
public class ParcelJson {

    /** Longer than anything that somebody can send at once to be written in a row. */
    private static final int LONGEST_ROW = 2 * 1024 * 1024;

    private final JsonMapper mapper;
    private final ObjectReader reader;

    ParcelJson(JsonMapper mapper) {
        this.mapper = mapper;
        this.reader = mapper.reader().without(StreamReadFeature.AUTO_CLOSE_SOURCE);
    }

    /** They are already JSON, so it is only a matter of putting them one behind another. */
    public void write(Parcel rows, OutputStream out) throws IOException {
        var first = true;
        write("{", out);
        for (var table : rows.rows().entrySet()) {
            write((first ? "" : ",\n") + mapper.writeValueAsString(table.getKey()) + ":[", out);
            first = false;
            var separator = "\n";
            for (var row : table.getValue()) {
                write(separator, out);
                write(row, out);
                separator = ",\n";
            }
            write("]", out);
        }
        write("}", out);
    }

    private static void write(String text, OutputStream out) throws IOException {
        out.write(text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Refuses when it is something else, when there are more than so many, or when one of them is too long. Whoever opened
     * it has to close it.
     */
    public void read(InputStream in, int most, BiConsumer<String, String> what) {
        var tables = new HashSet<String>();
        var howMany = 0;
        try (var parser = reader.createParser(in)) {
            expect(parser.nextToken() == JsonToken.START_OBJECT);
            while (parser.nextToken() == JsonToken.PROPERTY_NAME) {
                var table = parser.currentName();
                expect(tables.add(table) && parser.nextToken() == JsonToken.START_ARRAY);
                while (parser.nextToken() == JsonToken.START_OBJECT) {
                    howMany++;
                    mustFit(howMany <= most);
                    what.accept(table, rowIn(parser));
                }
                expect(parser.currentToken() == JsonToken.END_ARRAY);
            }
            expect(parser.currentToken() == JsonToken.END_OBJECT);
        } catch (JacksonException nonsense) {
            throw new RefusedException(ArchiveProblem.FILE_NOT_VALID, nonsense);
        }
    }

    /** From one side to the other, without understanding it. */
    private String rowIn(JsonParser parser) {
        var row = new ShortText();
        try (var generator = mapper.createGenerator(row)) {
            generator.copyCurrentStructureExact(parser);
        }
        return row.toString();
    }

    /** What there is in a row can be a list without an end. */
    private static final class ShortText extends StringWriter {

        @Override
        public void write(char[] text, int offset, int length) {
            mustFit(getBuffer().length() + length <= LONGEST_ROW);
            super.write(text, offset, length);
        }

        @Override
        public void write(String text, int offset, int length) {
            mustFit(getBuffer().length() + length <= LONGEST_ROW);
            super.write(text, offset, length);
        }
    }

    private static void expect(boolean what) {
        if (!what) {
            throw new RefusedException(ArchiveProblem.FILE_NOT_VALID);
        }
    }

    private static void mustFit(boolean fits) {
        if (!fits) {
            throw new RefusedException(ArchiveProblem.FILE_TOO_BIG);
        }
    }
}
