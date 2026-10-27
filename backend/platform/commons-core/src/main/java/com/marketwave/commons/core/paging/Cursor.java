package com.marketwave.commons.core.paging;

import com.marketwave.commons.core.error.BadRequestException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

/**
 * Opaque keyset-pagination cursor: the sort value of the last row seen plus its ID as a
 * tie-breaker. Queries continue with {@code WHERE (sort, id) < (:sort, :id)}, which stays
 * fast at any depth, unlike OFFSET paging, which has to scan and discard skipped rows.
 */
public record Cursor(String sortValue, UUID id) {

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    public String encode() {
        String raw = sortValue + "|" + id;
        return ENCODER.encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static Cursor decode(String token) {
        try {
            String raw = new String(DECODER.decode(token), StandardCharsets.UTF_8);
            int separator = raw.lastIndexOf('|');
            if (separator < 0) {
                throw new IllegalArgumentException("missing separator");
            }
            return new Cursor(raw.substring(0, separator), UUID.fromString(raw.substring(separator + 1)));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("INVALID_CURSOR", "The pagination cursor is malformed");
        }
    }
}
