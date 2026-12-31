package io.github.aldepe.taverna.archive.infrastructure.rows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** A file with a campaign that somebody has opened and changed. They cannot put the seal again, but the rest is as it has to be. */
final class ForgedFile {

    private static final JsonMapper JSON = JsonMapper.shared();
    private static final String ABOUT = "taverna.json";

    private final Map<String, byte[]> parts = new LinkedHashMap<>();
    private boolean careless;

    ForgedFile(byte[] original) throws IOException {
        try (var zip = new ZipInputStream(new ByteArrayInputStream(original))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                parts.put(entry.getName(), zip.readAllBytes());
            }
        }
    }

    /** Without the spaces that the database puts, so that it is easier to find something in them. */
    ForgedFile rows(UnaryOperator<String> change) {
        return part(
                "rows.json",
                content -> change.apply(JSON.readTree(content).toString()).getBytes(StandardCharsets.UTF_8));
    }

    ForgedFile about(UnaryOperator<String> change) {
        return part(ABOUT, text(change));
    }

    ForgedFile images(UnaryOperator<byte[]> change) {
        parts.replaceAll((name, content) -> name.startsWith("images/") ? change.apply(content) : content);
        return this;
    }

    ForgedFile part(String name, UnaryOperator<byte[]> change) {
        parts.put(name, change.apply(parts.get(name)));
        return this;
    }

    byte[] part(String name) {
        return parts.get(name);
    }

    ForgedFile without(String name) {
        parts.remove(name);
        return this;
    }

    /** They forget that the file says what each part of it looks like. */
    ForgedFile carelessly() {
        careless = true;
        return this;
    }

    private static UnaryOperator<byte[]> text(UnaryOperator<String> change) {
        return content ->
                change.apply(new String(content, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
    }

    byte[] bytes() throws Exception {
        if (!careless && parts.containsKey(ABOUT)) {
            var about = (ObjectNode) JSON.readTree(parts.get(ABOUT));
            var digests = about.putObject("digests");
            for (var part : parts.entrySet()) {
                var digest = MessageDigest.getInstance("SHA-256").digest(part.getValue());
                digests.put(part.getKey(), HexFormat.of().formatHex(digest));
            }
            parts.put(ABOUT, JSON.writeValueAsBytes(about));
        }
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(out)) {
            for (var part : parts.entrySet()) {
                zip.putNextEntry(new ZipEntry(part.getKey()));
                zip.write(part.getValue());
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }
}
