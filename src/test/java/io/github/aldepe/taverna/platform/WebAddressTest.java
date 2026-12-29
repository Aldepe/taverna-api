package io.github.aldepe.taverna.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WebAddressTest {

    private final WebAddress web = new WebAddress(URI.create("http://192.168.1.20:8100/"));

    @Test
    void theSecretsGoWhereTheBrowserDoesNotSendThem() {
        assertThat(web.join("abc")).isEqualTo("http://192.168.1.20:8100/unirse#abc");
        assertThat(web.resetPassword("abc")).isEqualTo("http://192.168.1.20:8100/contrasena#abc");
        assertThat(web.createAccount("abc", "def")).isEqualTo("http://192.168.1.20:8100/cuenta-nueva#abc.def");
        assertThat(web.createAccount("abc", null)).isEqualTo("http://192.168.1.20:8100/cuenta-nueva#abc");
    }

    @ParameterizedTest
    @ValueSource(strings = {"localhost:8100", "/taverna", "ftp://192.168.1.20", "http:/nothing"})
    void theServerDoesNotStartWithAnAddressThatNobodyCouldOpen(String address) {
        assertThatIllegalStateException().isThrownBy(() -> new WebAddress(URI.create(address)));
    }
}
