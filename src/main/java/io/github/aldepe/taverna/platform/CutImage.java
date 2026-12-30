package io.github.aldepe.taverna.platform;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** How an image that is cut in pieces comes and goes. */
public final class CutImage {

    public static final String IN_WORDS =
            "Each piece is a JPEG of 512 pixels on each side, or what is left at the end of a row and of a column. They"
                    + " go from left to right and from top to bottom";

    /** What is seen of a piece is in its address, so when that changes it is another address. */
    private static final CacheControl FOREVER =
            CacheControl.maxAge(Duration.ofDays(365)).cachePrivate().immutable();

    private CutImage() {}

    /** They come in only one file, because each part of a form has its cost and there can be hundreds of them. */
    public static List<byte[]> unpacked(byte[] all, List<Integer> sizes) {
        var pieces = new ArrayList<byte[]>();
        var from = 0;
        for (int size : sizes) {
            if (size < 1 || size > all.length - from) {
                return List.of();
            }
            pieces.add(Arrays.copyOfRange(all, from, from + size));
            from += size;
        }
        return pieces;
    }

    /** The browser can keep it when what it asked for is what is seen now. */
    public static ResponseEntity<byte[]> answer(byte[] piece, String print, String askedFor) {
        return ResponseEntity.ok()
                .cacheControl(print.equals(askedFor) ? FOREVER : CacheControl.noStore())
                .contentType(MediaType.IMAGE_JPEG)
                .body(piece);
    }
}
