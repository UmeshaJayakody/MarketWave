package com.marketwave.commerce.infrastructure.payhere;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/**
 * PayHere's hashes: MD5, upper-case hex, over the merchant ID, order, amount, currency (and
 * the status for notifications) and the MD5 of the merchant secret. The secret itself never
 * leaves the server, so a browser cannot forge either one.
 */
final class PayHereSignatures {

    private PayHereSignatures() {
    }

    /** "1500.00": two decimals, no grouping, as PayHere formats amounts. */
    static String amount(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Sent with the checkout form, so PayHere knows the amount was not edited on the way. */
    static String checkout(String merchantId, String orderId, String amount, String currency, String secret) {
        return md5(merchantId + orderId + amount + currency + md5(secret));
    }

    /** {@code md5sig} on the server-to-server notification. */
    static String notification(String merchantId, String orderId, String amount, String currency, String statusCode,
                               String secret) {
        return md5(merchantId + orderId + amount + currency + statusCode + md5(secret));
    }

    /** Constant-time comparison, so response timing reveals nothing about the expected value. */
    static boolean matches(String expected, String actual) {
        return actual != null && MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                actual.toUpperCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
    }

    private static String md5(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
