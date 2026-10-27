package com.marketwave.commerce.infrastructure.payhere;

import com.marketwave.commerce.application.port.PaymentGateway;
import com.marketwave.commerce.domain.Payment;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * PayHere (a Sri Lankan card and wallet gateway), Checkout API. The browser posts a signed
 * form to PayHere; after paying, PayHere calls {@code notify_url} server to server with a
 * signed result, which is the only thing trusted (the browser coming back is just navigation).
 * Status codes: 2 success, 0 pending, -1 cancelled, -2 failed, -3 charged back.
 */
public class PayHereGateway implements PaymentGateway {

    private final String name;
    private final String checkoutUrl;
    private final String merchantId;
    private final String merchantSecret;
    private final String frontendUrl;
    private final String notifyUrl;

    public PayHereGateway(String checkoutUrl, String merchantId, String merchantSecret, String frontendUrl,
                          String publicApiUrl) {
        this("PAYHERE", checkoutUrl, merchantId, merchantSecret, frontendUrl, publicApiUrl);
    }

    protected PayHereGateway(String name, String checkoutUrl, String merchantId, String merchantSecret,
                             String frontendUrl, String publicApiUrl) {
        if (merchantId == null || merchantId.isBlank() || merchantSecret == null || merchantSecret.isBlank()) {
            throw new IllegalStateException("PayHere needs PAYHERE_MERCHANT_ID and PAYHERE_MERCHANT_SECRET");
        }
        this.name = name;
        this.checkoutUrl = checkoutUrl;
        this.merchantId = merchantId;
        this.merchantSecret = merchantSecret;
        this.frontendUrl = frontendUrl;
        this.notifyUrl = publicApiUrl + "/api/v1/payments/payhere/notify";
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public Checkout checkout(Payment payment, Customer customer) {
        String orderId = payment.getId().toString();
        String amount = PayHereSignatures.amount(payment.getAmount());
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("merchant_id", merchantId);
        fields.put("return_url", frontendUrl + "/billing/return?payment=" + orderId);
        fields.put("cancel_url", frontendUrl + "/billing/return?payment=" + orderId + "&cancelled=1");
        fields.put("notify_url", notifyUrl);
        fields.put("order_id", orderId);
        fields.put("items", payment.getQuantity() == 1 ? "1 ad slot" : payment.getQuantity() + " ad slots");
        fields.put("currency", payment.getCurrency());
        fields.put("amount", amount);
        fields.put("first_name", customer.firstName());
        fields.put("last_name", customer.lastName());
        fields.put("email", customer.email());
        // Required by the form; not collected for digital goods.
        fields.put("phone", "0000000000");
        fields.put("address", "Online");
        fields.put("city", "Online");
        fields.put("country", "Sri Lanka");
        fields.put("hash", PayHereSignatures.checkout(merchantId, orderId, amount, payment.getCurrency(), merchantSecret));
        return new Checkout("POST", checkoutUrl, fields);
    }

    @Override
    public Optional<Report> verify(Map<String, String> notification) {
        String orderId = notification.get("order_id");
        String amount = notification.get("payhere_amount");
        String currency = notification.get("payhere_currency");
        String statusCode = notification.get("status_code");
        if (orderId == null || amount == null || currency == null || statusCode == null
                || !merchantId.equals(notification.get("merchant_id"))) {
            return Optional.empty();
        }
        String expected = PayHereSignatures.notification(merchantId, orderId, amount, currency, statusCode, merchantSecret);
        if (!PayHereSignatures.matches(expected, notification.get("md5sig"))) {
            return Optional.empty();
        }
        return Optional.of(new Report(parseUuid(orderId), outcome(statusCode), parseAmount(amount), currency,
                notification.get("payment_id"), notification.get("status_message")));
    }

    protected String merchantId() {
        return merchantId;
    }

    protected String merchantSecret() {
        return merchantSecret;
    }

    protected String frontendUrl() {
        return frontendUrl;
    }

    private static Outcome outcome(String statusCode) {
        return switch (statusCode.strip()) {
            case "2" -> Outcome.SUCCEEDED;
            case "0" -> Outcome.PENDING;
            case "-1" -> Outcome.CANCELLED;
            case "-3" -> Outcome.CHARGED_BACK;
            default -> Outcome.FAILED;
        };
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static BigDecimal parseAmount(String value) {
        try {
            return new BigDecimal(value.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
