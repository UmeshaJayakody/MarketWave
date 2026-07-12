package com.marketwave.commerce.application.port;

import com.marketwave.commerce.domain.Payment;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A payment provider (Strategy): how to send a buyer to its checkout, and how to trust what
 * it reports back. PayHere in production, a mock locally; the rest of the service does not
 * know which.
 */
public interface PaymentGateway {

    /** e.g. PAYHERE */
    String name();

    /** An HTML form the browser posts to start paying. */
    record Checkout(String method, String actionUrl, Map<String, String> fields) {
    }

    record Customer(String firstName, String lastName, String email) {
    }

    enum Outcome { SUCCEEDED, PENDING, CANCELLED, FAILED, CHARGED_BACK }

    /** What a verified notification says. */
    record Report(UUID paymentId, Outcome outcome, BigDecimal amount, String currency, String reference,
                  String message) {
    }

    Checkout checkout(Payment payment, Customer customer);

    /** Empty when the notification's signature does not check out (it is then ignored). */
    Optional<Report> verify(Map<String, String> notification);

    /**
     * A signed notification as the gateway would send it after a test checkout. Only the
     * mock gateway can do this; real gateways return empty.
     */
    default Optional<Map<String, String>> simulate(Payment payment, boolean succeed) {
        return Optional.empty();
    }
}
