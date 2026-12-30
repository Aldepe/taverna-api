package io.github.aldepe.taverna.platform;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

class CallerTest {

    private static MockHttpServletRequest from(String address) {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr(address);
        return request;
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"127.0.0.1", "0:0:0:0:0:0:0:1", "192.168.1.40", "10.0.0.7", "172.20.3.4", "fe80::1", "fd12::7"})
    void thisPcAndItsNetworkAreNear(String address) {
        assertThat(Caller.of(from(address)).isNear()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"203.0.113.7", "2001:db8::7", "100.101.102.103", "unknown", "localhost", ""})
    void nobodyElseIs(String address) {
        assertThat(Caller.of(from(address)).isNear()).isFalse();
    }

    /** It would mean that a tunnel has brought them, and that the server has not believed what it says. */
    @ParameterizedTest
    @ValueSource(strings = {"X-Forwarded-For", "Forwarded"})
    void nobodyIsNearIfSomebodyElseHasBroughtThem(String header) {
        var request = from("127.0.0.1");
        request.addHeader(header, "for=203.0.113.7");

        assertThat(Caller.of(request).isNear()).isFalse();
    }

    /** With an address of the new kind, each house has more of them than anybody could try. */
    @ParameterizedTest
    @CsvSource({
        "203.0.113.7,            203.0.113.7",
        "2001:db8:1:2:3:4:5:6,   2001:db8:1:2::/64",
        "2001:db8:1:2:aa:bb:c:d, 2001:db8:1:2::/64",
        "unknown,                unknown"
    })
    void allTheDevicesOfAHouseCountAsOne(String address, String house) {
        assertThat(Caller.of(from(address)).house()).isEqualTo(house);
    }

    /** A name would have to be asked to somebody, and whoever calls could have written any. */
    @Test
    void aNameIsNeverLookedUp() {
        assertThat(Caller.of(from("example.com")).house()).isEqualTo("example.com");
    }
}
