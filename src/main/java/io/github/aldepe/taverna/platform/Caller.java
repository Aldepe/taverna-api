package io.github.aldepe.taverna.platform;

import jakarta.servlet.http.HttpServletRequest;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Where a request comes from. Whoever arrives from the Internet comes through a tunnel that runs in this same PC, and by
 * now the server has already put their address in the place of the one of the tunnel.
 */
public final class Caller {

    private static final Pattern ADDRESS = Pattern.compile("[0-9a-fA-F:.]+(%\\w+)?");
    private static final int BYTES_OF_A_HOUSE = 8;
    /** The private addresses of the new kind begin with these seven bits, and Java does not know them. */
    private static final int PRIVATE = 0xfc;

    private static final int SEVEN_BITS = 0xfe;

    private final String text;
    private final Optional<InetAddress> address;
    private final boolean isBroughtBySomebody;

    private Caller(String text, boolean isBroughtBySomebody) {
        this.text = text;
        this.address = read(text);
        this.isBroughtBySomebody = isBroughtBySomebody;
    }

    /** With one of these headers there is a tunnel that the server has not believed, so nobody knows who it is. */
    public static Caller of(HttpServletRequest request) {
        var isBrought = Stream.of("X-Forwarded-For", "Forwarded").anyMatch(header -> request.getHeader(header) != null);
        return new Caller(request.getRemoteAddr(), isBrought);
    }

    /** A name is not an address. Java would ask the Internet about it, and whoever calls may have written it. */
    private static Optional<InetAddress> read(String text) {
        if (text == null || !ADDRESS.matcher(text).matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(InetAddress.getByName(text));
        } catch (UnknownHostException e) {
            return Optional.empty();
        }
    }

    /** This PC, or another device of its own network. */
    public boolean isNear() {
        return !isBroughtBySomebody && address.filter(Caller::isPrivate).isPresent();
    }

    private static boolean isPrivate(InetAddress address) {
        return address.isLoopbackAddress()
                || address.isSiteLocalAddress()
                || address.isLinkLocalAddress()
                || address instanceof Inet6Address && (address.getAddress()[0] & SEVEN_BITS) == PRIVATE;
    }

    /**
     * To count what each one tries. With the new addresses every house has more than anybody could count, so all of them
     * are the same one.
     */
    public String house() {
        return address.filter(Inet6Address.class::isInstance)
                .map(it -> firstHalfOf(it.getAddress()) + "::/64")
                .orElse(text);
    }

    private static String firstHalfOf(byte[] address) {
        var groups = new StringBuilder();
        for (var i = 0; i < BYTES_OF_A_HOUSE; i += 2) {
            var group = (address[i] & 0xff) << Byte.SIZE | address[i + 1] & 0xff;
            groups.append(i == 0 ? "" : ":").append(Integer.toHexString(group));
        }
        return groups.toString();
    }
}
