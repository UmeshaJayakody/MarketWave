package com.marketwave.gateway.web;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClientAddressTest {

    /** The defaults: loopback and the private ranges, where MarketWave's own proxies live. */
    private final ClientAddress address = new ClientAddress(
            List.of("127.0.0.0/8", "::1", "10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "fc00::/7"));

    @Test
    void aVisitorConnectingDirectlyIsTheConnectionsAddress() {
        assertThat(address.resolve("203.0.113.7", List.of())).isEqualTo("203.0.113.7");
    }

    @Test
    void aVisitorCantChooseTheirAddressByWritingTheHeader() {
        // Straight to the gateway: the header is the visitor's own words, so it's ignored.
        assertThat(address.resolve("203.0.113.7", List.of("198.51.100.1"))).isEqualTo("203.0.113.7");
        // Through the TLS proxy, which adds the real address on the right of what was sent.
        assertThat(address.resolve("10.0.0.5", List.of("198.51.100.1, 203.0.113.7"))).isEqualTo("203.0.113.7");
    }

    @Test
    void throughSeveralOfOurProxiesTheFirstOutsideAddressCounts() {
        // Dealer site: TLS proxy, then the frontend server, then the gateway.
        assertThat(address.resolve("172.18.0.4", List.of("203.0.113.7, 10.0.0.5"))).isEqualTo("203.0.113.7");
        // Header values split over several lines read as one list.
        assertThat(address.resolve("172.18.0.4", List.of("203.0.113.7", "10.0.0.5"))).isEqualTo("203.0.113.7");
    }

    @Test
    void locallyEverythingIsOurOwnSoTheLeftmostAddressIsTaken() {
        assertThat(address.resolve("127.0.0.1", List.of("127.0.0.1"))).isEqualTo("127.0.0.1");
        assertThat(address.resolve("127.0.0.1", List.of())).isEqualTo("127.0.0.1");
    }

    @Test
    void anythingButAnAddressStopsTheWalk() {
        assertThat(address.resolve("10.0.0.5", List.of("evil.example, 203.0.113.7"))).isEqualTo("203.0.113.7");
        assertThat(address.resolve("10.0.0.5", List.of("unknown"))).isEqualTo("10.0.0.5");
        assertThat(address.resolve("10.0.0.5", List.of("<script>"))).isEqualTo("10.0.0.5");
    }

    @Test
    void ipv6Works() {
        assertThat(address.resolve("::1", List.of("2001:db8::7"))).isEqualTo("2001:db8::7");
        assertThat(address.resolve("2001:db8::9", List.of("2001:db8::7"))).isEqualTo("2001:db8::9");
    }

    @Test
    void rangesMatchOnTheirLeadingBits() {
        assertThat(address.isTrusted("172.31.255.255")).isTrue();
        assertThat(address.isTrusted("172.32.0.1")).isFalse();
        assertThat(address.isTrusted("192.168.1.10")).isTrue();
        assertThat(address.isTrusted("8.8.8.8")).isFalse();
        assertThat(address.isTrusted("fd12::1")).isTrue();
    }

    @Test
    void aBadRangeIsRefusedAtStart() {
        assertThatThrownBy(() -> new ClientAddress(List.of("proxy.local"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ClientAddress(List.of("10.0.0.0/40"))).isInstanceOf(IllegalArgumentException.class);
    }
}
