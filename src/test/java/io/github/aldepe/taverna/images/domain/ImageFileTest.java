package io.github.aldepe.taverna.images.domain;

import static io.github.aldepe.taverna.images.domain.ImageProblem.IMAGE_TOO_BIG;
import static io.github.aldepe.taverna.images.domain.ImageProblem.NOT_AN_IMAGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.images.Pictures;
import io.github.aldepe.taverna.shared.RefusedException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ImageFileTest {

    @Test
    void theSizeComesFromTheFile() {
        assertThat(ImageFile.read(Pictures.webp())).isEqualTo(new ImageFile(ImageFormat.WEBP, 40, 24, 544));
        assertThat(ImageFile.read(Pictures.png(320, 200)))
                .extracting(ImageFile::format, ImageFile::width, ImageFile::height)
                .containsExactly(ImageFormat.PNG, 320, 200);
        assertThat(ImageFile.read(Pictures.jpeg(320, 200)))
                .extracting(ImageFile::format, ImageFile::width, ImageFile::height)
                .containsExactly(ImageFormat.JPEG, 320, 200);
    }

    /** The other two ways of writing a WebP, which have the size in other places. */
    @Test
    void aSimpleWebpAlsoSaysItsSize() {
        var withLoss = chunk("VP8 ", new byte[] {0, 0, 0, (byte) 0x9D, 0x01, 0x2A, 40, 0, 24, 0, 0, 0});
        // 14 bits for the width, less one, and 14 for the height.
        var sizes = 39 | 23 << 14;
        var withoutLoss = chunk(
                "VP8L",
                ByteBuffer.allocate(12)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .put((byte) 0x2F)
                        .putInt(sizes)
                        .array());

        for (var file : new byte[][] {withLoss, withoutLoss}) {
            assertThat(ImageFile.read(file)).isEqualTo(new ImageFile(ImageFormat.WEBP, 40, 24, file.length));
        }
    }

    static Stream<byte[]> whatIsNotAnImage() {
        return Stream.of(
                new byte[0],
                new byte[100],
                "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8),
                "<svg xmlns='http://www.w3.org/2000/svg' onload='alert(1)'/>".getBytes(StandardCharsets.UTF_8),
                "GIF89a and a lot of other things behind it".getBytes(StandardCharsets.UTF_8),
                cut(Pictures.webp()),
                cut(Pictures.png(320, 200)),
                cut(Pictures.jpeg(320, 200)),
                withSomethingBehind(Pictures.webp()),
                withSomethingBehind(Pictures.png(320, 200)),
                withSomethingBehind(Pictures.jpeg(320, 200)),
                // It says it is a JPEG and nothing else.
                new byte[] {
                    (byte) 0xFF,
                    (byte) 0xD8,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    (byte) 0xFF,
                    (byte) 0xD9
                });
    }

    @ParameterizedTest
    @MethodSource("whatIsNotAnImage")
    void nothingElseIsAccepted(byte[] content) {
        refused(() -> ImageFile.read(content), NOT_AN_IMAGE);
    }

    @Test
    void eachKindHasItsLimit() {
        var wide = Pictures.png(1025, 10);

        assertThat(Image.checked(ImageKind.MAP, wide).width()).isEqualTo(1025);
        refused(() -> Image.checked(ImageKind.TOKEN, wide), IMAGE_TOO_BIG);
        refused(() -> Image.checked(ImageKind.MAP, Pictures.png(10, 8193)), IMAGE_TOO_BIG);
    }

    private static byte[] chunk(String name, byte[] data) {
        return ByteBuffer.allocate(20 + data.length)
                .order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".getBytes(StandardCharsets.US_ASCII))
                .putInt(12 + data.length)
                .put(("WEBP" + name).getBytes(StandardCharsets.US_ASCII))
                .putInt(data.length)
                .put(data)
                .array();
    }

    private static byte[] cut(byte[] image) {
        return Arrays.copyOf(image, image.length - 5);
    }

    private static byte[] withSomethingBehind(byte[] image) {
        var more = Arrays.copyOf(image, image.length + 20);
        Arrays.fill(more, image.length, more.length, (byte) 'x');
        return more;
    }

    private static void refused(org.assertj.core.api.ThrowableAssert.ThrowingCallable action, ImageProblem reason) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(action).returns(reason, RefusedException::reason);
    }
}
