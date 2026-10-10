package com.marketwave.commerce.application;

import com.marketwave.commerce.application.port.ListingDirectory;
import com.marketwave.commerce.domain.Preorder;
import com.marketwave.commerce.domain.PreorderMessage;
import com.marketwave.commerce.domain.PreorderMessageRepository;
import com.marketwave.commerce.domain.PreorderRepository;
import com.marketwave.commerce.domain.PreorderSetting;
import com.marketwave.commerce.domain.PreorderSettingRepository;
import com.marketwave.commerce.domain.PreorderStage;
import com.marketwave.commerce.domain.PreorderStatus;
import com.marketwave.commerce.domain.PreorderUpdate;
import com.marketwave.commerce.domain.PreorderUpdateRepository;
import com.marketwave.commerce.domain.event.PreorderCancelled;
import com.marketwave.commerce.domain.event.PreorderCapacityChanged;
import com.marketwave.commerce.domain.event.PreorderDepositRecorded;
import com.marketwave.commerce.domain.event.PreorderMessagePosted;
import com.marketwave.commerce.domain.event.PreorderRegistered;
import com.marketwave.commerce.domain.event.PreorderRemoved;
import com.marketwave.commerce.domain.event.PreorderStageChanged;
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
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Pre-orders: a dealer lists a vehicle that is on its way, buyers register for it until the
 * places run out, and the dealer moves each person through the ad's stages ("Shipping", "At
 * the port"), writes to one person or everyone at once, and records deposits paid to them
 * directly. Places can't be overbooked: a registration locks the ad's settings row while it
 * counts and adds itself.
 */
@Service
public class PreorderService {

    public record StageView(String key, String label) {
    }

    /** What anyone sees about a pre-order ad: whether it takes registrations, and how full it is. */
    public record AdView(UUID adId, boolean preOrder, boolean takesRegistrations, boolean open, int places,
                         int registered, String note, List<StageView> stages) {
    }

    public record StageCount(String key, String label, int people) {
    }

    /** One of the dealer's pre-order ads, with how its places and stages are filling. */
    public record DealerAdView(UUID adId, String title, String slug, String imageUrl, boolean live,
                               YearMonth expectedArrival, boolean open, int places, int registered, int completed,
                               int deposits, String note, List<StageCount> stages) {
    }

    public record DepositView(BigDecimal amount, String currency, String reference, LocalDate paidOn) {
    }

    /** One registration from the viewer's side; {@code fromWebsite} when it came from the dealer's own site. */
    public record RegistrationView(UUID id, UUID adId, String title, String slug, String imageUrl, Preorder.Party role,
                                   String buyerName, String email, String phone, String message, PreorderStatus status,
                                   String stageKey, String stageLabel, int stageIndex, int stageCount,
                                   DepositView deposit, String closedReason, Instant createdAt, Instant updatedAt,
                                   boolean fromWebsite) {
    }

    public enum StepState { DONE, CURRENT, NEXT }

    /** One of the ad's stages, as far as this person has got: when they reached it, and the dealer's note. */
    public record StepView(String key, String label, StepState state, Instant at, String note) {
    }

    public record UpdateView(PreorderUpdate.Kind kind, String stage, String note, String by, Instant at) {
    }

    public record MessageView(UUID id, boolean mine, String from, String body, boolean broadcast, Instant sentAt) {
    }

    public record Detail(RegistrationView registration, List<StepView> steps, List<UpdateView> history,
                         List<MessageView> messages) {
    }

    /** The dealer's pre-orders in numbers, for their dashboard. */
    public record Stats(int vehicles, int places, int registered, int active, int completed, int deposits) {
    }

    public record NewRegistration(UUID adId, String phone, String message, String idempotencyKey) {
    }

    public record Registered(RegistrationView registration, boolean created) {
    }

    public record Settings(int places, boolean open, String note, List<PreorderSetting.StageInput> stages) {
    }

    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_-]{8,100}");
    private static final Pattern PHONE = Pattern.compile("[0-9+()\\s-]{7,30}");
    private static final int MAX_MESSAGE = 2000;

    private final PreorderRepository preorders;
    private final PreorderMessageRepository messages;
    private final PreorderSettingRepository settings;
    private final PreorderUpdateRepository updates;
    private final ListingDirectory listings;
    private final DomainEventPublisher events;
    private final Clock clock;

    public PreorderService(PreorderRepository preorders, PreorderMessageRepository messages,
                           PreorderSettingRepository settings, PreorderUpdateRepository updates,
                           ListingDirectory listings, DomainEventPublisher events, Clock clock) {
        this.preorders = preorders;
        this.messages = messages;
        this.settings = settings;
        this.updates = updates;
        this.listings = listings;
        this.events = events;
        this.clock = clock;
    }

    // ── Anyone ──────────────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public AdView ad(UUID adId) {
        Optional<ListingDirectory.Listing> listing = listings.find(adId);
        PreorderSetting setting = settingOf(adId);
        int registered = registered(adId);
        boolean preOrder = listing.map(ListingDirectory.Listing::preOrder).orElse(false);
        boolean live = listing.map(ListingDirectory.Listing::live).orElse(false);
        return new AdView(adId, preOrder, preOrder && live && setting.takesRegistrations(registered), setting.isOpen(),
                setting.getPlaces(), registered, setting.getNote(), stages(setting));
    }

    // ── Buyers ──────────────────────────────────────────────────────────────────────────────

    /**
     * A buyer registers. Idempotent on the Idempotency-Key header: sending the same request
     * again returns the registration it made, instead of taking a second place.
     */
    @Transactional
    public Registered register(AuthenticatedUser buyer, NewRegistration request) {
        if (request.idempotencyKey() == null || !KEY.matcher(request.idempotencyKey()).matches()) {
            throw new BadRequestException("IDEMPOTENCY_KEY_REQUIRED",
                    "Send an Idempotency-Key header (8 to 100 letters, digits, - or _) with each registration");
        }
        Optional<Preorder> earlier = preorders.findByBuyerIdAndIdempotencyKey(buyer.id(), request.idempotencyKey());
        if (earlier.isPresent()) {
            return new Registered(view(earlier.get(), buyer.id(), settingOf(earlier.get().getAdId())), false);
        }
        if (!buyer.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address to pre-order vehicles");
        }
        if (request.phone() == null || !PHONE.matcher(request.phone().strip()).matches()) {
            throw new BadRequestException("INVALID_PHONE", "Enter a phone number the dealer can call");
        }
        ListingDirectory.Listing listing = listings.find(request.adId()).filter(ListingDirectory.Listing::live)
                .orElseThrow(() -> new NotFoundException("Live ad", request.adId()));
        if (!listing.preOrder()) {
            throw new BusinessRuleException("NOT_A_PREORDER", "This vehicle isn't taking pre-orders");
        }
        if (!buyer.mayUseStore(listing.storeId())) {
            // A dealer website's customer pre-orders that dealer's vehicles only.
            throw new NotFoundException("Live ad", request.adId());
        }
        Instant now = clock.instant();
        PreorderSetting setting = locked(request.adId(), now);
        // Under the lock: a second registration for this ad waits here until this one commits,
        // so a retry sent at the same moment finds the first one and gets it back.
        Optional<Preorder> raced = preorders.findByBuyerIdAndIdempotencyKey(buyer.id(), request.idempotencyKey());
        if (raced.isPresent()) {
            return new Registered(view(raced.get(), buyer.id(), setting), false);
        }
        preorders.findFirstByAdIdAndBuyerIdAndStatus(request.adId(), buyer.id(), PreorderStatus.ACTIVE)
                .ifPresent(open -> {
                    throw new ConflictException("PREORDER_EXISTS", "You have already registered for this vehicle",
                            Map.of("preorderId", open.getId()));
                });
        int registered = registered(request.adId());
        if (!setting.isOpen()) {
            throw new BusinessRuleException("PREORDERS_CLOSED", "The dealer has closed registration for this vehicle");
        }
        if (registered >= setting.getPlaces()) {
            throw new BusinessRuleException("PREORDERS_FULL", "All places for this vehicle are taken");
        }
        Preorder preorder = preorders.save(new Preorder(new Preorder.Request(listing.adId(), listing.ownerId(),
                listing.title(), listing.slug(), listing.imageUrl(), buyer.id(), name(buyer), buyer.email(),
                request.phone(), request.message(), listing.currency(), setting.firstStage().key(),
                request.idempotencyKey(), buyer.site())));
        updates.save(new PreorderUpdate(preorder.getId(), PreorderUpdate.Kind.REGISTERED, setting.firstStage(), null,
                buyer.id(), now));
        events.publish(Topics.COMMERCE_EVENTS, new PreorderRegistered(preorder.getId(), preorder.getAdId(),
                preorder.getTitle(), preorder.getSlug(), preorder.getSellerId(), buyer.id(), preorder.getBuyerName(),
                registered + 1, setting.getPlaces()));
        capacityChanged(setting, registered + 1);
        return new Registered(view(preorder, buyer.id(), setting), true);
    }

    @Transactional(readOnly = true)
    public List<RegistrationView> mine(AuthenticatedUser buyer) {
        List<Preorder> found = preorders.findByBuyerIdOrderByCreatedAtDesc(buyer.id(), Limit.of(100));
        Map<UUID, PreorderSetting> byAd = settingsFor(found.stream().map(Preorder::getAdId).toList());
        return found.stream().map(preorder -> view(preorder, buyer.id(), byAd.get(preorder.getAdId()))).toList();
    }

    @Transactional(readOnly = true)
    public Detail get(AuthenticatedUser user, UUID preorderId) {
        return detail(involving(user, preorderId), user.id());
    }

    @Transactional
    public Detail cancel(AuthenticatedUser buyer, UUID preorderId, String reason) {
        Preorder preorder = involving(buyer, preorderId);
        if (preorder.partyOf(buyer.id()) != Preorder.Party.BUYER) {
            throw new ForbiddenException("NOT_YOUR_REGISTRATION", "Only the buyer can cancel; the dealer removes");
        }
        Instant now = clock.instant();
        PreorderSetting setting = locked(preorder.getAdId(), now);
        preorder.cancel(reason, now);
        updates.save(new PreorderUpdate(preorder.getId(), PreorderUpdate.Kind.CANCELLED, null, preorder.getClosedReason(),
                buyer.id(), now));
        events.publish(Topics.COMMERCE_EVENTS, new PreorderCancelled(preorder.getId(), preorder.getAdId(),
                preorder.getTitle(), preorder.getSellerId(), preorder.getBuyerId(), preorder.getBuyerName(),
                preorder.getClosedReason()));
        capacityChanged(setting, registered(preorder.getAdId()));
        return detail(preorder, buyer.id());
    }

    /** A note in one registration's thread, from either side. */
    @Transactional
    public Detail post(AuthenticatedUser user, UUID preorderId, String body) {
        Preorder preorder = involving(user, preorderId);
        String text = text(body);
        messages.save(new PreorderMessage(preorder.getId(), user.id(), text, clock.instant()));
        events.publish(Topics.COMMERCE_EVENTS, new PreorderMessagePosted(preorder.getId(), preorder.getAdId(),
                preorder.getTitle(), user.id(), preorder.otherParty(user.id()), preview(text)));
        return detail(preorder, user.id());
    }

    // ── Dealers ─────────────────────────────────────────────────────────────────────────────

    /** The dealer's pre-order ads, with places and stages filling, newest first. */
    @Transactional(readOnly = true)
    public List<DealerAdView> dealerAds(AuthenticatedUser dealer) {
        List<ListingDirectory.Listing> ads = listings.preOrdersOf(dealer.id());
        Map<UUID, PreorderSetting> byAd = settingsFor(ads.stream().map(ListingDirectory.Listing::adId).toList());
        Map<UUID, List<Preorder>> people = preorders.findBySellerIdAndStatusIn(dealer.id(), PreorderStatus.HOLDING_A_PLACE)
                .stream().collect(Collectors.groupingBy(Preorder::getAdId));
        return ads.stream().map(ad -> {
            PreorderSetting setting = byAd.get(ad.adId());
            List<Preorder> holding = people.getOrDefault(ad.adId(), List.of());
            Map<String, Long> perStage = holding.stream().collect(Collectors.groupingBy(Preorder::getStageKey, Collectors.counting()));
            List<StageCount> stages = setting.stages().stream()
                    .map(stage -> new StageCount(stage.key(), stage.label(), perStage.getOrDefault(stage.key(), 0L).intValue()))
                    .toList();
            return new DealerAdView(ad.adId(), ad.title(), ad.slug(), ad.imageUrl(), ad.live(),
                    ad.expectedArrival() == null ? null : YearMonth.from(ad.expectedArrival()), setting.isOpen(),
                    setting.getPlaces(), holding.size(),
                    (int) holding.stream().filter(p -> p.getStatus() == PreorderStatus.COMPLETED).count(),
                    (int) holding.stream().filter(p -> p.getDepositAmount() != null).count(),
                    setting.getNote(), stages);
        }).toList();
    }

    @Transactional(readOnly = true)
    public Stats stats(AuthenticatedUser dealer) {
        List<DealerAdView> ads = dealerAds(dealer);
        return new Stats(ads.size(), ads.stream().mapToInt(DealerAdView::places).sum(),
                ads.stream().mapToInt(DealerAdView::registered).sum(),
                ads.stream().mapToInt(ad -> ad.registered() - ad.completed()).sum(),
                ads.stream().mapToInt(DealerAdView::completed).sum(),
                ads.stream().mapToInt(DealerAdView::deposits).sum());
    }

    @Transactional
    public AdView changeSettings(AuthenticatedUser dealer, UUID adId, Settings change) {
        dealersPreOrder(dealer, adId);
        Instant now = clock.instant();
        PreorderSetting setting = locked(adId, now);
        setting.change(change.places(), change.open(), change.note(), change.stages(), registered(adId),
                preorders.stagesInUse(adId, PreorderStatus.HOLDING_A_PLACE), now);
        settings.save(setting);
        capacityChanged(setting, registered(adId));
        return ad(adId);
    }

    /** Everyone who registered for one of the dealer's vehicles, first come first. */
    @Transactional(readOnly = true)
    public List<RegistrationView> registrations(AuthenticatedUser dealer, UUID adId) {
        dealersPreOrder(dealer, adId);
        PreorderSetting setting = settingOf(adId);
        return preorders.findByAdIdOrderByCreatedAtAsc(adId).stream()
                .map(preorder -> view(preorder, dealer.id(), setting)).toList();
    }

    /** Moves the chosen people to a stage, each told with the dealer's note. Returns how many moved. */
    @Transactional
    public int moveToStage(AuthenticatedUser dealer, UUID adId, Collection<UUID> preorderIds, String stageKey, String note) {
        dealersPreOrder(dealer, adId);
        if (preorderIds == null || preorderIds.isEmpty()) {
            throw new BadRequestException("NOBODY_CHOSEN", "Choose at least one person");
        }
        PreorderSetting setting = settingOf(adId);
        PreorderStage stage = setting.stage(stageKey);
        boolean last = setting.isLastStage(stageKey);
        Instant now = clock.instant();
        int moved = 0;
        for (Preorder preorder : preorders.findByAdIdAndIdIn(adId, preorderIds)) {
            if (!preorder.getStatus().holdsPlace() || !preorder.moveTo(stage, last)) {
                continue;
            }
            updates.save(new PreorderUpdate(preorder.getId(), PreorderUpdate.Kind.STAGE, stage, note, dealer.id(), now));
            events.publish(Topics.COMMERCE_EVENTS, new PreorderStageChanged(preorder.getId(), adId, preorder.getTitle(),
                    preorder.getSlug(), preorder.getSellerId(), preorder.getBuyerId(), stage.label(),
                    note == null || note.isBlank() ? null : note.strip(), last));
            moved++;
        }
        return moved;
    }

    /**
     * One message to several people at once: everyone still waiting for the vehicle, or the
     * people chosen. Each gets it in their own thread. Returns how many it went to.
     */
    @Transactional
    public int broadcast(AuthenticatedUser dealer, UUID adId, String body, Collection<UUID> preorderIds) {
        dealersPreOrder(dealer, adId);
        String text = text(body);
        List<Preorder> recipients = preorderIds == null || preorderIds.isEmpty()
                ? preorders.findByAdIdAndStatusIn(adId, Set.of(PreorderStatus.ACTIVE))
                : preorders.findByAdIdAndIdIn(adId, preorderIds).stream().filter(p -> p.getStatus().holdsPlace()).toList();
        if (recipients.isEmpty()) {
            throw new BusinessRuleException("NOBODY_TO_MESSAGE", "Nobody is registered to send this to");
        }
        Instant now = clock.instant();
        for (Preorder preorder : recipients) {
            messages.save(new PreorderMessage(preorder.getId(), dealer.id(), text, now, true));
            events.publish(Topics.COMMERCE_EVENTS, new PreorderMessagePosted(preorder.getId(), adId, preorder.getTitle(),
                    dealer.id(), preorder.getBuyerId(), preview(text)));
        }
        return recipients.size();
    }

    @Transactional
    public Detail recordDeposit(AuthenticatedUser dealer, UUID preorderId, BigDecimal amount, String reference, LocalDate paidOn) {
        Preorder preorder = dealersRegistration(dealer, preorderId);
        Instant now = clock.instant();
        preorder.recordDeposit(amount, reference, paidOn, LocalDate.ofInstant(now, ZoneId.of("Asia/Colombo")));
        String note = preorder.getCurrency() + " " + amount.toPlainString()
                + (preorder.getDepositReference() == null ? "" : " (" + preorder.getDepositReference() + ")");
        updates.save(new PreorderUpdate(preorder.getId(), PreorderUpdate.Kind.DEPOSIT, null, note, dealer.id(), now));
        events.publish(Topics.COMMERCE_EVENTS, new PreorderDepositRecorded(preorder.getId(), preorder.getAdId(),
                preorder.getTitle(), preorder.getSellerId(), preorder.getBuyerId(), amount, preorder.getCurrency(), paidOn));
        return detail(preorder, dealer.id());
    }

    @Transactional
    public Detail remove(AuthenticatedUser dealer, UUID preorderId, String reason) {
        Preorder preorder = dealersRegistration(dealer, preorderId);
        Instant now = clock.instant();
        PreorderSetting setting = locked(preorder.getAdId(), now);
        preorder.remove(reason, now);
        updates.save(new PreorderUpdate(preorder.getId(), PreorderUpdate.Kind.REMOVED, null, preorder.getClosedReason(),
                dealer.id(), now));
        events.publish(Topics.COMMERCE_EVENTS, new PreorderRemoved(preorder.getId(), preorder.getAdId(),
                preorder.getTitle(), preorder.getSellerId(), preorder.getBuyerId(), preorder.getClosedReason()));
        capacityChanged(setting, registered(preorder.getAdId()));
        return detail(preorder, dealer.id());
    }

    /** A pre-order ad just went live: tell search how many places it has. */
    @Transactional
    public void preOrderLive(UUID adId) {
        capacityChanged(settingOf(adId), registered(adId));
    }

    // ── Helpers ─────────────────────────────────────────────────────────────────────────────

    private PreorderSetting settingOf(UUID adId) {
        return settings.findById(adId).orElseGet(() -> new PreorderSetting(adId, clock.instant()));
    }

    private Map<UUID, PreorderSetting> settingsFor(Collection<UUID> adIds) {
        Map<UUID, PreorderSetting> found = settings.findAllById(Set.copyOf(adIds)).stream()
                .collect(Collectors.toMap(PreorderSetting::getAdId, Function.identity()));
        Map<UUID, PreorderSetting> all = new HashMap<>(found);
        adIds.forEach(adId -> all.computeIfAbsent(adId, id -> new PreorderSetting(id, clock.instant())));
        return all;
    }

    /** The ad's settings row, made if missing and locked for the rest of the transaction. */
    private PreorderSetting locked(UUID adId, Instant now) {
        settings.insertIfMissing(adId, PreorderSetting.DEFAULT_PLACES, now);
        return settings.findForUpdate(adId).orElseThrow();
    }

    private int registered(UUID adId) {
        return (int) preorders.countByAdIdAndStatusIn(adId, PreorderStatus.HOLDING_A_PLACE);
    }

    private void capacityChanged(PreorderSetting setting, int registered) {
        events.publish(Topics.COMMERCE_EVENTS, new PreorderCapacityChanged(setting.getAdId(), setting.getPlaces(),
                registered, setting.isOpen()));
    }

    /** One of the dealer's own pre-order ads (only stores list pre-orders). */
    private ListingDirectory.Listing dealersPreOrder(AuthenticatedUser dealer, UUID adId) {
        ListingDirectory.Listing listing = listings.find(adId).orElseThrow(() -> new NotFoundException("Ad", adId));
        if (!listing.ownerId().equals(dealer.id())) {
            throw new ForbiddenException("NOT_YOUR_AD", "Only the dealer who listed this vehicle can do this");
        }
        if (!listing.preOrder()) {
            throw new BusinessRuleException("NOT_A_PREORDER", "This vehicle isn't listed as a pre-order");
        }
        return listing;
    }

    private Preorder dealersRegistration(AuthenticatedUser dealer, UUID preorderId) {
        Preorder preorder = involving(dealer, preorderId);
        if (preorder.partyOf(dealer.id()) != Preorder.Party.SELLER) {
            throw new ForbiddenException("NOT_YOUR_AD", "Only the dealer can do this");
        }
        return preorder;
    }

    private Preorder involving(AuthenticatedUser user, UUID preorderId) {
        return preorders.findById(preorderId).filter(preorder -> preorder.involves(user.id()))
                .orElseThrow(() -> new NotFoundException("Pre-order", preorderId));
    }

    private Detail detail(Preorder preorder, UUID viewerId) {
        PreorderSetting setting = settingOf(preorder.getAdId());
        List<PreorderUpdate> history = updates.findByPreorderIdOrderByAtAsc(preorder.getId());
        int current = Math.max(0, setting.indexOf(preorder.getStageKey()));
        List<PreorderStage> stages = setting.stages();
        List<StepView> steps = new ArrayList<>();
        for (int i = 0; i < stages.size(); i++) {
            PreorderStage stage = stages.get(i);
            // The latest time this person reached the stage (a dealer can move someone back and forward).
            Optional<PreorderUpdate> reached = history.stream()
                    .filter(update -> stage.key().equals(update.getStageKey()))
                    .max(Comparator.comparing(PreorderUpdate::getAt));
            StepState state = i < current ? StepState.DONE : i == current ? StepState.CURRENT : StepState.NEXT;
            steps.add(new StepView(stage.key(), stage.label(), state,
                    state == StepState.NEXT ? null : reached.map(PreorderUpdate::getAt).orElse(null),
                    state == StepState.NEXT ? null : reached.map(PreorderUpdate::getNote).orElse(null)));
        }
        List<UpdateView> lines = history.stream().map(update -> new UpdateView(update.getKind(), update.getStageLabel(),
                update.getNote(), who(update.getActorId(), preorder, viewerId), update.getAt())).toList();
        List<MessageView> thread = messages.findByPreorderIdOrderBySentAt(preorder.getId()).stream()
                .map(message -> new MessageView(message.getId(), message.getSenderId().equals(viewerId),
                        who(message.getSenderId(), preorder, viewerId), message.getBody(), message.isBroadcast(),
                        message.getSentAt()))
                .toList();
        return new Detail(view(preorder, viewerId, setting), steps, lines, thread);
    }

    private static String who(UUID actorId, Preorder preorder, UUID viewerId) {
        return actorId.equals(viewerId) ? "You" : actorId.equals(preorder.getSellerId()) ? "Dealer" : preorder.getBuyerName();
    }

    private static RegistrationView view(Preorder preorder, UUID viewerId, PreorderSetting setting) {
        int index = setting.indexOf(preorder.getStageKey());
        String label = index < 0 ? preorder.getStageKey() : setting.stages().get(index).label();
        DepositView deposit = preorder.getDepositAmount() == null ? null : new DepositView(preorder.getDepositAmount(),
                preorder.getCurrency(), preorder.getDepositReference(), preorder.getDepositPaidOn());
        return new RegistrationView(preorder.getId(), preorder.getAdId(), preorder.getTitle(), preorder.getSlug(),
                preorder.getImageUrl(), preorder.partyOf(viewerId), preorder.getBuyerName(), preorder.getEmail(),
                preorder.getPhone(), preorder.getMessage(), preorder.getStatus(), preorder.getStageKey(), label,
                Math.max(0, index), setting.stages().size(), deposit, preorder.getClosedReason(),
                preorder.getCreatedAt(), preorder.getUpdatedAt(), preorder.isFromWebsite());
    }

    private static List<StageView> stages(PreorderSetting setting) {
        return setting.stages().stream().map(stage -> new StageView(stage.key(), stage.label())).toList();
    }

    private static String text(String body) {
        String text = body == null ? "" : body.strip();
        if (text.isEmpty() || text.length() > MAX_MESSAGE) {
            throw new BadRequestException("INVALID_MESSAGE", "Write a message of up to 2,000 characters");
        }
        return text;
    }

    private static String preview(String text) {
        return text.length() <= 140 ? text : text.substring(0, 139) + "…";
    }

    private static String name(AuthenticatedUser user) {
        String name = user.displayName() == null || user.displayName().isBlank() ? "Buyer" : user.displayName().strip();
        return name.length() <= 80 ? name : name.substring(0, 80);
    }
}
