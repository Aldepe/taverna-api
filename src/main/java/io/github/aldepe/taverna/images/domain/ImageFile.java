package io.github.aldepe.taverna.images.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * What a file really is. It is read from the file itself, because its name and what the request says about it can be
 * anything. It also has to end where an image ends, so that nothing else travels behind.
 */
public record ImageFile(ImageFormat format, int width, int height, int bytes) {

    private static final byte[] PNG_START = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] PNG_END = {'I', 'E', 'N', 'D', (byte) 0xAE, 0x42, 0x60, (byte) 0x82};
    private static final int SMALLEST = 30;

    public static ImageFile read(byte[] content) {
        try {
            if (content.length < SMALLEST) {
                throw notAnImage();
            }
            var file = ByteBuffer.wrap(content);
            if (text(content, 0).equals("RIFF") && text(content, 8).equals("WEBP")) {
                return webp(file.order(ByteOrder.LITTLE_ENDIAN));
            }
            if (startsWith(content, PNG_START)) {
                return png(file);
            }
            if (unsigned(file.getShort(0)) == 0xFFD8) {
                return jpeg(file);
            }
            throw notAnImage();
        } catch (IndexOutOfBoundsException cut) {
            throw notAnImage();
        }
    }

    private static ImageFile webp(ByteBuffer file) {
        if (file.getInt(4) + 8 != file.limit()) {
            throw notAnImage();
        }
        return switch (text(file.array(), 12)) {
            // The general one: with transparency, a colour profile or several pictures.
            case "VP8X" -> of(ImageFormat.WEBP, file, 1 + threeBytes(file, 24), 1 + threeBytes(file, 27));
            case "VP8L" -> {
                var sizes = file.getInt(21);
                yield of(ImageFormat.WEBP, file, 1 + (sizes & 0x3FFF), 1 + (sizes >>> 14 & 0x3FFF));
            }
            case "VP8 " -> of(ImageFormat.WEBP, file, file.getShort(26) & 0x3FFF, file.getShort(28) & 0x3FFF);
            default -> throw notAnImage();
        };
    }

    private static ImageFile png(ByteBuffer file) {
        if (!text(file.array(), 12).equals("IHDR") || !endsWith(file.array(), PNG_END)) {
            throw notAnImage();
        }
        return of(ImageFormat.PNG, file, file.getInt(16), file.getInt(20));
    }

    /** It is a row of parts, each one with its length, and one of them says the size. */
    private static ImageFile jpeg(ByteBuffer file) {
        if (unsigned(file.getShort(file.limit() - 2)) != 0xFFD9) {
            throw notAnImage();
        }
        var at = 2;
        while (true) {
            var part = unsigned(file.getShort(at));
            if (part < 0xFFC0) {
                throw notAnImage();
            }
            if (part <= 0xFFCF && part != 0xFFC4 && part != 0xFFC8 && part != 0xFFCC) {
                return of(ImageFormat.JPEG, file, unsigned(file.getShort(at + 7)), unsigned(file.getShort(at + 5)));
            }
            at += 2 + unsigned(file.getShort(at + 2));
        }
    }

    private static ImageFile of(ImageFormat format, ByteBuffer file, int width, int height) {
        if (width < 1 || height < 1) {
            throw notAnImage();
        }
        return new ImageFile(format, width, height, file.limit());
    }

    private static RefusedException notAnImage() {
        return new RefusedException(ImageProblem.NOT_AN_IMAGE);
    }

    private static String text(byte[] content, int at) {
        return new String(content, at, 4, StandardCharsets.ISO_8859_1);
    }

    private static boolean startsWith(byte[] content, byte[] start) {
        return Arrays.equals(content, 0, start.length, start, 0, start.length);
    }

    private static boolean endsWith(byte[] content, byte[] end) {
        return Arrays.equals(content, content.length - end.length, content.length, end, 0, end.length);
    }

    private static int unsigned(short value) {
        return value & 0xFFFF;
    }

    private static int threeBytes(ByteBuffer file, int at) {
        return file.getInt(at) & 0xFFFFFF;
    }
}
