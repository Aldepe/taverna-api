package io.github.aldepe.taverna.platform;

import java.net.URI;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The addresses of the web that travel outside the browser, in a message or in a chat.
 *
 * <p>The root comes from the settings and never from the request, because whoever makes a request can write anything in
 * it. The secrets go after the #, which browsers keep for themselves.
 */
@Component
public final class WebAddress {

    private final String root;

    WebAddress(@Value("${taverna.public-url}") URI root) {
        if (root.getHost() == null || !Stream.of("http", "https").toList().contains(root.getScheme())) {
            throw new IllegalStateException("taverna.public-url is not a web address: " + root);
        }
        this.root = root.toString().replaceAll("/+$", "");
    }

    public String signIn() {
        return root + "/entrar";
    }

    public String createAccount(String secret, String invitation) {
        return root + "/cuenta-nueva#"
                + Stream.of(secret, invitation == null ? "" : invitation)
                        .filter(part -> !part.isEmpty())
                        .collect(Collectors.joining("."));
    }

    public String resetPassword(String secret) {
        return root + "/contrasena#" + secret;
    }

    public String join(String invitation) {
        return root + "/unirse#" + invitation;
    }
}
