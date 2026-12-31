package io.github.aldepe.taverna.images.infrastructure.painting;

import io.github.aldepe.taverna.images.application.StencilPort;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.springframework.stereotype.Component;

/** With what every Java brings to work with images. A piece takes some milliseconds. */
@Component
class JpegStencil implements StencilPort {

    /** Like parchment that nobody has painted on. The web covers it anyway. */
    private static final Color NOTHING = new Color(0xE6D7B5);

    private static final float QUALITY = 0.9f;

    @Override
    public byte[] paintOver(byte[] piece, int cell, Covered covered) {
        try {
            var picture = ImageIO.read(new ByteArrayInputStream(piece));
            var brush = picture.createGraphics();
            brush.setColor(NOTHING);
            for (var y = 0; y * cell < picture.getHeight(); y++) {
                for (var x = 0; x * cell < picture.getWidth(); x++) {
                    if (covered.at(x, y)) {
                        brush.fillRect(x * cell, y * cell, cell, cell);
                    }
                }
            }
            brush.dispose();
            return toJpeg(picture);
        } catch (IOException error) {
            throw new UncheckedIOException("A piece of an image could not be read", error);
        }
    }

    private static byte[] toJpeg(BufferedImage picture) throws IOException {
        var writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try {
            var how = writer.getDefaultWriteParam();
            how.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            how.setCompressionQuality(QUALITY);
            var content = new ByteArrayOutputStream();
            try (var out = new MemoryCacheImageOutputStream(content)) {
                writer.setOutput(out);
                writer.write(null, new IIOImage(picture, null, null), how);
            }
            return content.toByteArray();
        } finally {
            writer.dispose();
        }
    }
}
