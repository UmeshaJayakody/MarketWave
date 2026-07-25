package com.marketwave.commerce.application;

import com.marketwave.commerce.application.port.ListingDirectory;
import com.marketwave.commerce.domain.Preorder;
import com.marketwave.commerce.domain.PreorderMessage;
import com.marketwave.commerce.domain.PreorderMessageRepository;
import com.marketwave.commerce.domain.PreorderRepository;
import com.marketwave.commerce.domain.PreorderSetting;
import com.marketwave.commerce.domain.PreorderSettingRepository;
import com.marketwave.commerce.domain.PreorderStatus;
import com.marketwave.commerce.domain.event.PreorderCreated;
import com.marketwave.commerce.domain.event.PreorderMessagePosted;
import com.marketwave.commerce.domain.event.PreorderStatusChanged;
import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Reservations ("preorders"): a seller takes them for an ad, a buyer asks, and the seller
 * works through them (contacted, accepted, declined) while both write in a short thread.
 */
@Service
public class PreorderService {

    public record SettingView(UUID adId, boolean enabled, String note) {
    }

    /** One reservation from the viewer's side; {@code moves} are the statuses the viewer may set next. */
    public record PreorderView(UUID id, UUID adId, String title, String slug, String imageUrl, PreorderStatus.Party role,
                               String buyerName, String phone, String message, BigDecimal offerAmount, String currency,
                               PreorderStatus status, List<PreorderStatus> moves, Instant createdAt, Instant updatedAt) {
    }

    public record MessageView(UUID id, boolean mine, String from, String body, Instant sentAt) {
    }

    public record Detail(PreorderView preorder, List<MessageView> messages) {
    }

    public record NewPreorder(UUID adId, String phone, String message, BigDecimal offerAmount, String idempotencyKey) {
    }

    public record Created(PreorderView preorder, boolean created) {
    }

    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_-]{8,100}");
    private static final Pattern PHONE = Pattern.compile("[0-9+()\\s-]{7,30}");

    private final PreorderRepository preorders;
    private final PreorderMessageRepository messages;
    private final PreorderSettingRepository settings;
    private final ListingDirectory listings;
    private final DomainEventPublisher events;
    private final Clock clock;

    public PreorderService(PreorderRepository preorders, PreorderMessageRepository messages, PreorderSettingRepository settings,
                           ListingDirectory listings, DomainEventPublisher events, Clock clock) {
        this.preorders = preorders;
        this.messages = messages;
        this.settings = settings;
        this.listings = listings;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public SettingView setting(UUID adId) {
        return settings.findById(adId).map(PreorderService::view).orElse(new SettingView(adId, false, null));
    }

    /** The ad's owner turns reservations on or off. */
    @Transactional
    public SettingView changeSetting(AuthenticatedUser seller, UUID adId, boolean enabled, String note) {
        ListingDirectory.Listing listing = listings.find(adId).orElseThrow(() -> new NotFoundException("Ad", adId));
        if (!listing.ownerId().equals(seller.id())) {
            throw new ForbiddenException("NOT_YOUR_AD", "Only the seller can change this");
        }
        PreorderSetting setting = settings.findById(adId).orElseGet(() -> new PreorderSetting(adId));
        setting.change(enabled, note, clock.instant());
        return view(settings.save(setting));
    }

    /**
     * A buyer asks to reserve. Idempotent on the Idempotency-Key header: sending the same
     * request again returns the reservation it made, instead of a second one.
     */
    @Transactional
    public Created create(AuthenticatedUser buyer, NewPreorder request) {
        if (request.idempotencyKey() == null || !KEY.matcher(request.idempotencyKey()).matches()) {
            throw new BadRequestException("IDEMPOTENCY_KEY_REQUIRED",
                    "Send an Idempotency-Key header (8 to 100 letters, digits, - or _) with each reservation");
        }
        Optional<Preorder> earlier = preorders.findByBuyerIdAndIdempotencyKey(buyer.id(), request.idempotencyKey());
        if (earlier.isPresent()) {
            return new Created(view(earlier.get(), buyer.id()), false);
        }
        if (!buyer.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address to reserve vehicles");
        }
        if (request.phone() == null || !PHONE.matcher(request.phone().strip()).matches()) {
            throw new BadRequestException("INVALID_PHONE", "Enter a phone number the seller can call");
        }
        ListingDirectory.Listing listing = listings.find(request.adId()).filter(ListingDirectory.Listing::live)
                .orElseThrow(() -> new NotFoundException("Live ad", request.adId()));
        if (!settings.findById(request.adId()).map(PreorderSetting::isEnabled).orElse(false)) {
            throw new BusinessRuleException("PREORDERS_CLOSED", "The seller is not taking reservations for this vehicle");
        }
        preorders.findFirstByAdIdAndBuyerIdAndStatusIn(request.adId(), buyer.id(),
                        EnumSet.of(PreorderStatus.NEW, PreorderStatus.CONTACTED, PreorderStatus.ACCEPTED))
                .ifPresent(open -> {
                    throw new ConflictException("PREORDER_EXISTS", "You have already reserved this vehicle",
                            Map.of("preorderId", open.getId()));
                });
        Preorder preorder = preorders.save(new Preorder(new Preorder.Request(listing.adId(), listing.ownerId(),
                listing.title(), listing.slug(), listing.imageUrl(), buyer.id(), name(buyer), request.phone(),
                request.message(), request.offerAmount(), listing.currency(), request.idempotencyKey())));
        events.publish(Topics.COMMERCE_EVENTS, new PreorderCreated(preorder.getId(), preorder.getAdId(), preorder.getTitle(),
                preorder.getSlug(), preorder.getSellerId(), buyer.id(), preorder.getBuyerName(), preorder.getOfferAmount(),
                preorder.getCurrency()));
        return new Created(view(preorder, buyer.id()), true);
    }

    @Transactional(readOnly = true)
    public List<PreorderView> mine(AuthenticatedUser buyer) {
        return preorders.findByBuyerIdOrderByCreatedAtDesc(buyer.id(), Limit.of(100)).stream()
                .map(preorder -> view(preorder, buyer.id())).toList();
    }

    /** The seller's reservations, newest first, optionally only one status. */
    @Transactional(readOnly = true)
    public List<PreorderView> inbox(AuthenticatedUser seller, PreorderStatus status) {
        List<Preorder> found = status == null
                ? preorders.findBySellerIdOrderByCreatedAtDesc(seller.id(), Limit.of(100))
                : preorders.findBySellerIdAndStatusOrderByCreatedAtDesc(seller.id(), status, Limit.of(100));
        return found.stream().map(preorder -> view(preorder, seller.id())).toList();
    }

    @Transactional(readOnly = true)
    public Detail get(AuthenticatedUser user, UUID preorderId) {
        Preorder preorder = involving(user, preorderId);
        return detail(preorder, user.id());
    }

    @Transactional
    public Detail move(AuthenticatedUser user, UUID preorderId, PreorderStatus next) {
        Preorder preorder = involving(user, preorderId);
        if (preorder.moveTo(next, user.id())) {
            events.publish(Topics.COMMERCE_EVENTS, new PreorderStatusChanged(preorder.getId(), preorder.getAdId(),
                    preorder.getTitle(), preorder.getSlug(), preorder.getSellerId(), preorder.getBuyerId(),
                    next.name(), user.id()));
        }
        return detail(preorder, user.id());
    }

    @Transactional
    public Detail post(AuthenticatedUser user, UUID preorderId, String body) {
        Preorder preorder = involving(user, preorderId);
        String text = body == null ? "" : body.strip();
        if (text.isEmpty() || text.length() > 2000) {
            throw new BadRequestException("INVALID_MESSAGE", "Write a message of up to 2,000 characters");
        }
        messages.save(new PreorderMessage(preorder.getId(), user.id(), text, clock.instant()));
        events.publish(Topics.COMMERCE_EVENTS, new PreorderMessagePosted(preorder.getId(), preorder.getAdId(),
                preorder.getTitle(), user.id(), preorder.otherParty(user.id()),
                text.length() <= 140 ? text : text.substring(0, 139) + "…"));
        return detail(preorder, user.id());
    }

    private Preorder involving(AuthenticatedUser user, UUID preorderId) {
        return preorders.findById(preorderId).filter(preorder -> preorder.involves(user.id()))
                .orElseThrow(() -> new NotFoundException("Reservation", preorderId));
    }

    private Detail detail(Preorder preorder, UUID viewerId) {
        List<MessageView> thread = messages.findByPreorderIdOrderBySentAt(preorder.getId()).stream()
                .map(message -> {
                    boolean mine = message.getSenderId().equals(viewerId);
                    String from = mine ? "You" : message.getSenderId().equals(preorder.getSellerId()) ? "Seller"
                            : preorder.getBuyerName();
                    return new MessageView(message.getId(), mine, from, message.getBody(), message.getSentAt());
                })
                .toList();
        return new Detail(view(preorder, viewerId), thread);
    }

    private static PreorderView view(Preorder preorder, UUID viewerId) {
        PreorderStatus.Party role = preorder.partyOf(viewerId);
        List<PreorderStatus> moves = Arrays.stream(PreorderStatus.values())
                .filter(next -> preorder.getStatus().canMoveTo(next, role)).toList();
        return new PreorderView(preorder.getId(), preorder.getAdId(), preorder.getTitle(), preorder.getSlug(),
                preorder.getImageUrl(), role, preorder.getBuyerName(), preorder.getPhone(), preorder.getMessage(),
                preorder.getOfferAmount(), preorder.getCurrency(), preorder.getStatus(), moves, preorder.getCreatedAt(),
                preorder.getUpdatedAt());
    }

    private static SettingView view(PreorderSetting setting) {
        return new SettingView(setting.getAdId(), setting.isEnabled(), setting.getNote());
    }

    private static String name(AuthenticatedUser user) {
        String name = user.displayName() == null || user.displayName().isBlank() ? "Buyer" : user.displayName().strip();
        return name.length() <= 80 ? name : name.substring(0, 80);
    }
}
