package com.marketwave.commerce.infrastructure.payhere;

import com.marketwave.commerce.domain.Payment;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Local development and tests: behaves like PayHere (the same signed notifications, checked by
 * the same code) but checks out on a test page in the web app instead of taking money.
 */
public class MockPaymentGateway extends PayHereGateway {

    public MockPaymentGateway(String frontendUrl, String publicApiUrl) {
        super("MOCK", frontendUrl + "/billing/checkout/mock", "MOCK-MERCHANT", "mock-merchant-secret", frontendUrl,
                publicApiUrl);
    }

    @Override
    public Checkout checkout(Payment payment, Customer customer) {
        return new Checkout("GET", frontendUrl() + "/billing/checkout/mock", Map.of("payment", payment.getId().toString()));
    }

    @Override
    public Optional<Map<String, String>> simulate(Payment payment, boolean succeed) {
        String orderId = payment.getId().toString();
        String amount = PayHereSignatures.amount(payment.getAmount());
        String status = succeed ? "2" : "-2";
        Map<String, String> notification = new LinkedHashMap<>();
        notification.put("merchant_id", merchantId());
        notification.put("order_id", orderId);
        notification.put("payment_id", "TEST-" + UUID.randomUUID().toString().substring(0, 8));
        notification.put("payhere_amount", amount);
        notification.put("payhere_currency", payment.getCurrency());
        notification.put("status_code", status);
        notification.put("status_message", succeed ? "Test payment completed" : "Test card declined");
        notification.put("md5sig", PayHereSignatures.notification(merchantId(), orderId, amount, payment.getCurrency(),
                status, merchantSecret()));
        return Optional.of(notification);
    }
}
