package com.marketwave.commons.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.regex.Pattern;

/**
 * The visitor's address as the gateway worked it out ({@value #HEADER}): the gateway reads
 * X-Forwarded-For only through MarketWave's own proxies and replaces anything a caller sent,
 * so services take it as the request's remote address. Sessions, anonymous view counts and
 * per-visitor limits then see the visitor, not the gateway. Services are reachable only through
 * the gateway (inside the private network), which is what makes the header trustworthy.
 */
public class ClientAddressFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-MarketWave-Client";
    private static final Pattern IP_LITERAL = Pattern.compile("^[0-9A-Fa-f:.]{2,45}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String address = request.getHeader(HEADER);
        if (address == null || !IP_LITERAL.matcher(address).matches()) {
            chain.doFilter(request, response);
            return;
        }
        chain.doFilter(new HttpServletRequestWrapper(request) {
            @Override
            public String getRemoteAddr() {
                return address;
            }

            @Override
            public String getRemoteHost() {
                return address;
            }
        }, response);
    }
}
