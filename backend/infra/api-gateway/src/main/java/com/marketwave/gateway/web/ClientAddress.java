package com.marketwave.gateway.web;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Who is really asking: the address a request came from, seen through the proxies MarketWave
 * runs in front of the gateway (the frontend server for dealer sites, the TLS proxy in
 * production) and no others.
 * <p>
 * X-Forwarded-For is read from the right. While the address in hand is a trusted proxy's, the
 * entry it added (the next one to the left) is taken; the first address that isn't a trusted
 * proxy's is the visitor's. Whatever a browser wrote into the header itself sits further left
 * and is never reached, so it can't choose its own address.
 */
public final class ClientAddress {

    /** An IPv4 or IPv6 literal, so nothing here ever looks a name up. */
    private static final Pattern IP_LITERAL = Pattern.compile("^[0-9A-Fa-f:.]{2,45}$");

    private final List<Range> trusted;

    /** @param trustedProxies addresses or CIDR ranges, e.g. {@code 127.0.0.1/32}, {@code 10.0.0.0/8}, {@code ::1} */
    public ClientAddress(List<String> trustedProxies) {
        this.trusted = trustedProxies.stream().map(Range::parse).toList();
    }

    /**
     * @param peer         the address the connection came from
     * @param forwardedFor the X-Forwarded-For header's values, as received (may be empty)
     */
    public String resolve(String peer, List<String> forwardedFor) {
        List<String> entries = new ArrayList<>();
        for (String value : forwardedFor) {
            Arrays.stream(value.split(",")).map(String::trim).filter(entry -> !entry.isEmpty()).forEach(entries::add);
        }
        String current = peer;
        for (int i = entries.size() - 1; i >= 0 && isTrusted(current); i--) {
            String next = entries.get(i);
            if (literal(next) == null) {
                break;
            }
            current = next;
        }
        return current;
    }

    /** Whether the address is one of MarketWave's own (a proxy, or a machine on the private network). */
    public boolean isTrusted(String address) {
        byte[] bytes = literal(address);
        return bytes != null && trusted.stream().anyMatch(range -> range.contains(bytes));
    }

    private static byte[] literal(String address) {
        if (address == null || !IP_LITERAL.matcher(address).matches()) {
            return null;
        }
        try {
            return InetAddress.getByName(address).getAddress();
        } catch (UnknownHostException e) {
            return null;
        }
    }

    /** An address and how many of its leading bits a match must share. */
    private record Range(byte[] network, int prefix) {

        static Range parse(String cidr) {
            String[] parts = cidr.trim().split("/", 2);
            byte[] network = literal(parts[0]);
            if (network == null) {
                throw new IllegalArgumentException("Not an IP address or range: " + cidr);
            }
            int prefix = parts.length == 2 ? Integer.parseInt(parts[1]) : network.length * 8;
            if (prefix < 0 || prefix > network.length * 8) {
                throw new IllegalArgumentException("Bad prefix length in " + cidr);
            }
            return new Range(network, prefix);
        }

        boolean contains(byte[] address) {
            if (address.length != network.length) {
                return false;
            }
            int whole = prefix / 8;
            for (int i = 0; i < whole; i++) {
                if (address[i] != network[i]) {
                    return false;
                }
            }
            int rest = prefix % 8;
            if (rest == 0) {
                return true;
            }
            int mask = 0xFF << (8 - rest) & 0xFF;
            return (address[whole] & mask) == (network[whole] & mask);
        }
    }
}
