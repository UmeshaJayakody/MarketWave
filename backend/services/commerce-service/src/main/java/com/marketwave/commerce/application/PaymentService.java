package com.marketwave.commerce.application;

import com.marketwave.commerce.application.port.PaymentGateway;
import com.marketwave.commerce.application.port.PaymentGateway.Checkout;
import com.marketwave.commerce.application.port.PaymentGateway.Report;
import com.marketwave.commerce.domain.LedgerEntry;
import com.marketwave.commerce.domain.LedgerRepository;
import com.marketwave.commerce.domain.Payment;
import com.marketwave.commerce.domain.PaymentRepository;
import com.marketwave.commerce.domain.PricingRule;
import com.marketwave.commerce.domain.SlotPack;
import com.marketwave.commerce.domain.SlotWalletRepository;
import com.marketwave.commerce.domain.WebhookEvent;
import com.marketwave.commerce.domain.WebhookEventRepository;
import com.marketwave.commerce.domain.event.PaymentFailed;
import com.marketwave.commerce.domain.event.PaymentSucceeded;
import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Buying slots. Starting a checkout is idempotent on the client's {@code Idempotency-Key}:
 * a retry (double click, flaky network) gets the same payment, never a second charge. The
 * gateway's server-to-server notification settles it: in one transaction the payment is
 * marked paid, the credits are added and PaymentSucceeded is written to the outbox, and ads
 * that were waiting for a slot get one.
 */
@Service
public class PaymentService {

    public record PaymentView(UUID id, int categoryId, SlotPack product, int quantity, BigDecimal amount,
                              String currency, String gateway, Payment.Status status, String failureReason,
                              Instant createdAt, Instant completedAt) {
    }

    /** {@code checkout} is null once the payment is no longer pending. */
    public record CheckoutView(PaymentView payment, Checkout checkout, boolean created) {
    }

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_-]{8,100}");

    private final PaymentRepository payments;
    private final WebhookEventRepository webhooks;
    private final SlotWalletRepository wallets;
    private final LedgerRepository ledger;
    private final PricingService pricing;
    private final SlotService slots;
    private final PaymentGateway gateway;
    private final DomainEventPublisher events;
    private final JsonMapper json;
    private final Clock clock;
    private final TransactionTemplate tx;

    public PaymentService(PaymentRepository payments, WebhookEventRepository webhooks, SlotWalletRepository wallets,
                          LedgerRepository ledger, PricingService pricing, SlotService slots, PaymentGateway gateway,
                          DomainEventPublisher events, JsonMapper json, Clock clock,
                          PlatformTransactionManager transactionManager) {
        this.payments = payments;
        this.webhooks = webhooks;
        this.wallets = wallets;
        this.ledger = ledger;
        this.pricing = pricing;
        this.slots = slots;
        this.gateway = gateway;
        this.events = events;
        this.json = json;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
    }

    public CheckoutView checkout(AuthenticatedUser user, int categoryId, SlotPack pack, String country,
                                 String idempotencyKey) {
        if (idempotencyKey == null || !KEY.matcher(idempotencyKey).matches()) {
            throw new BadRequestException("IDEMPOTENCY_KEY_REQUIRED",
                    "Send an Idempotency-Key header (8 to 100 letters, digits, - or _) with each purchase");
        }
        String requestHash = sha256(categoryId + "|" + pack + "|" + country);
        Optional<Payment> earlier = tx.execute(status -> payments.findByUserIdAndIdempotencyKey(user.id(), idempotencyKey));
        if (earlier.isPresent()) {
            return replay(user, earlier.get(), requestHash);
        }
        PricingRule rule = pricing.ruleFor(country, categoryId);
        Payment payment;
        try {
            payment = tx.execute(status -> payments.saveAndFlush(new Payment(user.id(), categoryId, pack,
                    rule.priceOf(pack), rule.getCurrency(), gateway.name(), idempotencyKey, requestHash)));
        } catch (DataIntegrityViolationException raced) {
            // The same request arrived twice at once; answer like the one that won.
            return replay(user, tx.execute(status -> payments.findByUserIdAndIdempotencyKey(user.id(), idempotencyKey))
                    .orElseThrow(() -> raced), requestHash);
        }
        return new CheckoutView(view(payment), gateway.checkout(payment, customer(user)), true);
    }

    private CheckoutView replay(AuthenticatedUser user, Payment payment, String requestHash) {
        if (!payment.getRequestHash().equals(requestHash)) {
            throw new ConflictException("IDEMPOTENCY_KEY_REUSED",
                    "This Idempotency-Key was already used for a different purchase");
        }
        return new CheckoutView(view(payment), payment.isPending() ? gateway.checkout(payment, customer(user)) : null, false);
    }

    /**
     * A gateway notification. Every one is stored with what we made of it; only verified ones
     * for a known payment, with the amount we asked for, change anything.
     */
    public WebhookEvent.Outcome notify(Map<String, String> notification) {
        Optional<Report> report = gateway.verify(notification);
        String payload = json.writeValueAsString(notification);
        return tx.execute(status -> {
            WebhookEvent.Outcome outcome = report.map(this::apply).orElse(WebhookEvent.Outcome.BAD_SIGNATURE);
            UUID paymentId = report.map(Report::paymentId).orElse(null);
            webhooks.save(new WebhookEvent(gateway.name(), paymentId, payload, report.isPresent(), outcome, clock.instant()));
            if (outcome != WebhookEvent.Outcome.APPLIED && outcome != WebhookEvent.Outcome.PENDING) {
                log.warn("Payment notification for {} not applied: {}", paymentId, outcome);
            }
            return outcome;
        });
    }

    private WebhookEvent.Outcome apply(Report report) {
        Payment payment = report.paymentId() == null ? null : payments.findLocked(report.paymentId()).orElse(null);
        if (payment == null) {
            return WebhookEvent.Outcome.UNKNOWN_PAYMENT;
        }
        if (report.amount() == null || report.amount().compareTo(payment.getAmount()) != 0
                || !payment.getCurrency().equals(report.currency())) {
            return WebhookEvent.Outcome.AMOUNT_MISMATCH;
        }
        Instant now = clock.instant();
        return switch (report.outcome()) {
            case PENDING -> WebhookEvent.Outcome.PENDING;
            case SUCCEEDED -> {
                if (!payment.succeeded(report.reference(), now)) {
                    yield WebhookEvent.Outcome.DUPLICATE;
                }
                wallets.lock(payment.getUserId(), payment.getCategoryId()).add(payment.getQuantity(), now);
                ledger.save(LedgerEntry.purchase(payment.getUserId(), payment.getCategoryId(), payment.getQuantity(),
                        payment.getId(), now));
                events.publish(Topics.COMMERCE_EVENTS, new PaymentSucceeded(payment.getId(), payment.getUserId(),
                        payment.getCategoryId(), payment.getProduct().name(), payment.getQuantity(), payment.getAmount(),
                        payment.getCurrency()));
                slots.creditsAdded(payment.getUserId(), payment.getCategoryId());
                yield WebhookEvent.Outcome.APPLIED;
            }
            case CANCELLED, FAILED, CHARGED_BACK -> {
                Payment.Status status = report.outcome() == PaymentGateway.Outcome.CANCELLED
                        ? Payment.Status.CANCELLED : Payment.Status.FAILED;
                if (!payment.failed(status, report.reference(), report.message(), now)) {
                    yield WebhookEvent.Outcome.DUPLICATE;
                }
                events.publish(Topics.COMMERCE_EVENTS, new PaymentFailed(payment.getId(), payment.getUserId(),
                        status.name(), report.message(), payment.getAmount(), payment.getCurrency()));
                yield WebhookEvent.Outcome.APPLIED;
            }
        };
    }

    /** Local development only: the mock gateway's test checkout reports a result as PayHere would. */
    public PaymentView simulate(AuthenticatedUser user, UUID paymentId, boolean succeed) {
        Payment payment = tx.execute(status -> payments.findByIdAndUserId(paymentId, user.id()))
                .orElseThrow(() -> new NotFoundException("Payment", paymentId));
        Map<String, String> notification = gateway.simulate(payment, succeed)
                .orElseThrow(() -> new NotFoundException("Test checkout", paymentId));
        notify(notification);
        return get(user, paymentId);
    }

    public PaymentView get(AuthenticatedUser user, UUID paymentId) {
        return tx.execute(status -> payments.findByIdAndUserId(paymentId, user.id()))
                .map(PaymentService::view)
                .orElseThrow(() -> new NotFoundException("Payment", paymentId));
    }

    public List<PaymentView> recent(AuthenticatedUser user) {
        return tx.execute(status -> payments.findByUserIdOrderByCreatedAtDesc(user.id(), Limit.of(20)))
                .stream().map(PaymentService::view).toList();
    }

    private static PaymentGateway.Customer customer(AuthenticatedUser user) {
        String name = user.displayName() == null || user.displayName().isBlank() ? "MarketWave" : user.displayName().strip();
        int space = name.indexOf(' ');
        return space < 0
                ? new PaymentGateway.Customer(name, "Customer", user.email())
                : new PaymentGateway.Customer(name.substring(0, space), name.substring(space + 1), user.email());
    }

    static PaymentView view(Payment payment) {
        return new PaymentView(payment.getId(), payment.getCategoryId(), payment.getProduct(), payment.getQuantity(),
                payment.getAmount(), payment.getCurrency(), payment.getGateway(), payment.getStatus(),
                payment.getFailureReason(), payment.getCreatedAt(), payment.getCompletedAt());
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
