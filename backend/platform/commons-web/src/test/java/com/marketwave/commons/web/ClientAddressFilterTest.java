package com.marketwave.commons.web;

import jakarta.servlet.ServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ClientAddressFilterTest {

    private final ClientAddressFilter filter = new ClientAddressFilter();

    private String remoteAddressSeenWith(String header) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("172.23.208.1");
        if (header != null) {
            request.addHeader(ClientAddressFilter.HEADER, header);
        }
        AtomicReference<ServletRequest> seen = new AtomicReference<>();
        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(req));
        return seen.get().getRemoteAddr();
    }

    @Test
    void theGatewaysAddressForTheVisitorBecomesTheRemoteAddress() throws Exception {
        assertThat(remoteAddressSeenWith("203.0.113.7")).isEqualTo("203.0.113.7");
        assertThat(remoteAddressSeenWith("2001:db8::7")).isEqualTo("2001:db8::7");
    }

    @Test
    void withoutItOrWithSomethingElseTheConnectionsAddressStays() throws Exception {
        assertThat(remoteAddressSeenWith(null)).isEqualTo("172.23.208.1");
        assertThat(remoteAddressSeenWith("unknown")).isEqualTo("172.23.208.1");
        assertThat(remoteAddressSeenWith("203.0.113.7, 10.0.0.1")).isEqualTo("172.23.208.1");
    }
}
