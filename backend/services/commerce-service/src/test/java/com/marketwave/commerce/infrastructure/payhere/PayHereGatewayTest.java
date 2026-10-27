package com.marketwave.commerce.infrastructure.payhere;

import com.marketwave.commerce.application.port.PaymentGateway;
import com.marketwave.commerce.domain.Payment;
import com.marketwave.commerce.domain.SlotPack;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PayHereGatewayTest {

    private static final String MERCHANT = "1210000";
    private static final String SECRET = "sandbox-secret";

    private final PayHereGateway gateway = new PayHereGateway("https://sandbox.payhere.lk/pay/checkout", MERCHANT, SECRET,
            "https://marketwave.lk", "https://api.marketwave.lk");
    private final Payment payment = new Payment(java.util.UUID.randomUUID(), 1, SlotPack.SLOTS_5,
            new BigDecimal("6750.00"), "LKR", "PAYHERE", "key-12345678", "hash");

    /** PayHere's documented formula, written out independently of the code under test. */
    private static String md5(String value) throws Exception {
        return HexFormat.of().withUpperCase().formatHex(MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private Map<String, String> notification(String statusCode, String amount) throws Exception {
        Map<String, String> fields = new HashMap<>();
        fields.put("merchant_id", MERCHANT);
        fields.put("order_id", payment.getId().toString());
        fields.put("payment_id", "320025078020");
        fields.put("payhere_amount", amount);
        fields.put("payhere_currency", "LKR");
        fields.put("status_code", statusCode);
        fields.put("md5sig", md5(MERCHANT + payment.getId() + amount + "LKR" + statusCode + md5(SECRET)));
        return fields;
    }

    @Test
    void checkoutFormIsSignedAndPointsBackToUs() throws Exception {
        PaymentGateway.Checkout checkout = gateway.checkout(payment, new PaymentGateway.Customer("Nimal", "Perera", "nimal@example.com"));

        assertThat(checkout.method()).isEqualTo("POST");
        assertThat(checkout.actionUrl()).isEqualTo("https://sandbox.payhere.lk/pay/checkout");
        assertThat(checkout.fields())
                .containsEntry("amount", "6750.00")
                .containsEntry("items", "5 ad slots")
                .containsEntry("notify_url", "https://api.marketwave.lk/api/v1/payments/payhere/notify")
                .containsEntry("return_url", "https://marketwave.lk/billing/return?payment=" + payment.getId())
                .containsEntry("hash", md5(MERCHANT + payment.getId() + "6750.00" + "LKR" + md5(SECRET)));
    }

    @Test
    void trustsOnlyCorrectlySignedNotifications() throws Exception {
        assertThat(gateway.verify(notification("2", "6750.00"))).hasValueSatisfying(report -> {
            assertThat(report.paymentId()).isEqualTo(payment.getId());
            assertThat(report.outcome()).isEqualTo(PaymentGateway.Outcome.SUCCEEDED);
            assertThat(report.amount()).isEqualByComparingTo("6750.00");
            assertThat(report.reference()).isEqualTo("320025078020");
        });

        Map<String, String> tampered = notification("2", "6750.00");
        tampered.put("payhere_amount", "1.00");
        assertThat(gateway.verify(tampered)).isEmpty();

        Map<String, String> otherMerchant = notification("2", "6750.00");
        otherMerchant.put("merchant_id", "9999999");
        assertThat(gateway.verify(otherMerchant)).isEmpty();

        Map<String, String> lowercase = notification("-2", "6750.00");
        lowercase.put("md5sig", lowercase.get("md5sig").toLowerCase());
        assertThat(gateway.verify(lowercase)).hasValueSatisfying(report ->
                assertThat(report.outcome()).isEqualTo(PaymentGateway.Outcome.FAILED));
    }

    @Test
    void mapsStatusCodes() throws Exception {
        assertThat(gateway.verify(notification("0", "6750.00")).orElseThrow().outcome()).isEqualTo(PaymentGateway.Outcome.PENDING);
        assertThat(gateway.verify(notification("-1", "6750.00")).orElseThrow().outcome()).isEqualTo(PaymentGateway.Outcome.CANCELLED);
        assertThat(gateway.verify(notification("-3", "6750.00")).orElseThrow().outcome()).isEqualTo(PaymentGateway.Outcome.CHARGED_BACK);
    }

    @Test
    void theMockSignsLikePayHereAndChecksOutLocally() {
        MockPaymentGateway mock = new MockPaymentGateway("http://localhost:3000", "http://localhost:8080");

        assertThat(mock.checkout(payment, new PaymentGateway.Customer("N", "P", "n@example.com")).actionUrl())
                .isEqualTo("http://localhost:3000/billing/checkout/mock");
        Map<String, String> result = mock.simulate(payment, true).orElseThrow();
        assertThat(mock.verify(result)).hasValueSatisfying(report ->
                assertThat(report.outcome()).isEqualTo(PaymentGateway.Outcome.SUCCEEDED));
        assertThat(gateway.verify(result)).as("a real gateway rejects the mock's signature").isEmpty();
    }
}
