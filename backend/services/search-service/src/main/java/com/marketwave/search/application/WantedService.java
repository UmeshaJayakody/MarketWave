package com.marketwave.search.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.search.application.port.CityGazetteer;
import com.marketwave.search.application.port.WantedMatches;
import com.marketwave.search.application.port.WantedMatches.Ad;
import com.marketwave.search.domain.SearchCriteria;
import com.marketwave.search.domain.WantedRequest;
import com.marketwave.search.domain.WantedRequestRepository;
import com.marketwave.search.domain.event.WantedMatched;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Wanted requests: buyers post what they are looking for, new ads that fit are matched to
 * them as they are published (see {@link ListingProjection}), and sellers can offer an ad.
 */
@Service
public class WantedService {

    public static final int MAX_OPEN_PER_BUYER = 10;
    public static final int MAX_OFFERS_PER_SELLER = 3;
    static final int BOARD_SIZE = 60;

    public record WantedView(UUID id, String title, String description, String buyerName, String queryString,
                             BigDecimal budget, String placeName, Integer radiusKm, boolean open, int matchCount,
                             Instant createdAt, Instant expiresAt, boolean mine) {
    }

    public record MatchView(UUID adId, String slug, String title, BigDecimal price, String currency, String city,
                            String coverImageUrl, boolean live, boolean offered, String message, Instant matchedAt) {
    }

    public record NewRequest(String title, String description, Map<String, String> filters) {
    }

    private final WantedRequestRepository requests;
    private final WantedMatches matches;
    private final CriteriaParser parser;
    private final CityGazetteer gazetteer;
    private final DomainEventPublisher events;
    private final Clock clock;

    public WantedService(WantedRequestRepository requests, WantedMatches matches, CriteriaParser parser,
                         CityGazetteer gazetteer, DomainEventPublisher events, Clock clock) {
        this.requests = requests;
        this.matches = matches;
        this.parser = parser;
        this.gazetteer = gazetteer;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public WantedView post(AuthenticatedUser buyer, NewRequest request) {
        if (!buyer.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address to post a wanted request");
        }
        Instant now = clock.instant();
        if (requests.countByUserIdAndStatusAndExpiresAtAfter(buyer.id(), WantedRequest.Status.OPEN, now) >= MAX_OPEN_PER_BUYER) {
            throw new BusinessRuleException("WANTED_REQUEST_LIMIT",
                    "You can have " + MAX_OPEN_PER_BUYER + " open wanted requests. Close one to post another.");
        }
        Map<String, String> filters = new java.util.HashMap<>(request.filters() == null ? Map.of() : request.filters());
        filters.remove("q");
        filters.remove("storeId");
        filters.putIfAbsent("country", CriteriaParser.DEFAULT_COUNTRY);
        SearchCriteria criteria = parser.parse(filters);
        String place = filters.get("near") == null ? null
                : gazetteer.bySlug(criteria.country(), filters.get("near")).map(city -> city.name()).orElse(null);
        if (place == null && criteria.hasLocation()) {
            place = "a chosen area";
        }
        String queryString = CriteriaParser.canonical(filters, List.of());
        WantedRequest wanted = requests.save(new WantedRequest(buyer.id(), shortName(buyer.displayName()), request.title(),
                request.description(), queryString, criteria, place, now));
        return view(wanted, buyer.id(), now);
    }

    @Transactional(readOnly = true)
    public List<WantedView> board(String country, String category, Optional<AuthenticatedUser> viewer) {
        Instant now = clock.instant();
        String code = country == null || country.isBlank() ? CriteriaParser.DEFAULT_COUNTRY : country.strip().toUpperCase(Locale.ROOT);
        List<WantedRequest> open = category == null || category.isBlank()
                ? requests.findByStatusAndCountryAndExpiresAtAfterOrderByCreatedAtDesc(WantedRequest.Status.OPEN, code, now,
                Limit.of(BOARD_SIZE))
                : requests.findByStatusAndCountryAndCategoryAndExpiresAtAfterOrderByCreatedAtDesc(WantedRequest.Status.OPEN,
                code, category.strip(), now, Limit.of(BOARD_SIZE));
        UUID me = viewer.map(AuthenticatedUser::id).orElse(null);
        return open.stream().map(wanted -> view(wanted, me, now)).toList();
    }

    /** Open requests are public; a closed or expired one only to its buyer. */
    @Transactional(readOnly = true)
    public WantedView get(UUID id, Optional<AuthenticatedUser> viewer) {
        Instant now = clock.instant();
        UUID me = viewer.map(AuthenticatedUser::id).orElse(null);
        return requests.findById(id)
                .filter(wanted -> wanted.isOpen(now) || wanted.isOwnedBy(me))
                .map(wanted -> view(wanted, me, now))
                .orElseThrow(() -> new NotFoundException("Wanted request", id));
    }

    @Transactional(readOnly = true)
    public List<WantedView> mine(AuthenticatedUser buyer) {
        Instant now = clock.instant();
        return requests.findByUserIdOrderByCreatedAtDesc(buyer.id()).stream().map(wanted -> view(wanted, buyer.id(), now)).toList();
    }

    @Transactional(readOnly = true)
    public List<MatchView> matches(AuthenticatedUser buyer, UUID id) {
        owned(buyer, id);
        return matches.matchesOf(id).stream().map(match -> new MatchView(match.ad().id(), match.ad().slug(),
                match.ad().title(), match.ad().price(), match.ad().currency(), match.ad().city(), match.ad().coverImageUrl(),
                match.live(), match.offered(), match.message(), match.matchedAt())).toList();
    }

    @Transactional
    public WantedView close(AuthenticatedUser buyer, UUID id) {
        WantedRequest wanted = owned(buyer, id);
        wanted.close(clock.instant());
        return view(wanted, buyer.id(), clock.instant());
    }

    /** A seller offers one of their live ads; the buyer is told, with the seller's message. */
    @Transactional
    public MatchView offer(AuthenticatedUser seller, UUID id, UUID adId, String message) {
        Instant now = clock.instant();
        WantedRequest wanted = requests.findById(id).filter(request -> request.isOpen(now))
                .orElseThrow(() -> new NotFoundException("Open wanted request", id));
        if (wanted.isOwnedBy(seller.id())) {
            throw new BusinessRuleException("OWN_WANTED_REQUEST", "This is your own request");
        }
        String note = message == null || message.isBlank() ? null : message.strip();
        if (note != null && note.length() > 500) {
            throw new BadRequestException("INVALID_MESSAGE", "Keep the message under 500 characters");
        }
        Ad ad = matches.liveAdOf(adId, seller.id())
                .orElseThrow(() -> new NotFoundException("Your live ad", adId));
        if (matches.offersBy(id, seller.id()) >= MAX_OFFERS_PER_SELLER) {
            throw new BusinessRuleException("OFFER_LIMIT", "You can offer up to " + MAX_OFFERS_PER_SELLER + " vehicles per request");
        }
        if (!matches.recordOffer(id, adId, seller.id(), note, now)) {
            throw new ConflictException("ALREADY_MATCHED", "The buyer already has this vehicle on their list");
        }
        events.publish(Topics.SEARCH_EVENTS, new WantedMatched(wanted.getId(), wanted.getUserId(), wanted.getTitle(),
                ad.id(), ad.slug(), ad.title(), ad.price(), ad.currency(), ad.city(), ad.coverImageUrl(), true, note));
        return new MatchView(ad.id(), ad.slug(), ad.title(), ad.price(), ad.currency(), ad.city(), ad.coverImageUrl(),
                true, true, note, now);
    }

    private WantedRequest owned(AuthenticatedUser buyer, UUID id) {
        return requests.findById(id).filter(wanted -> wanted.isOwnedBy(buyer.id()))
                .orElseThrow(() -> new NotFoundException("Wanted request", id));
    }

    private static WantedView view(WantedRequest wanted, UUID viewer, Instant now) {
        return new WantedView(wanted.getId(), wanted.getTitle(), wanted.getDescription(), wanted.getBuyerName(),
                wanted.getQueryString(), wanted.getPriceMax(), wanted.getPlaceName(), wanted.getRadiusKm(),
                wanted.isOpen(now), wanted.getMatchCount(), wanted.getCreatedAt(), wanted.getExpiresAt(),
                wanted.isOwnedBy(viewer));
    }

    /** "Nimal Perera" as "Nimal P.": enough to be friendly, not enough to find someone. */
    static String shortName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return "A buyer";
        }
        String[] parts = displayName.strip().split("\\s+");
        String first = parts[0].length() > 40 ? parts[0].substring(0, 40) : parts[0];
        return parts.length > 1 ? first + " " + parts[parts.length - 1].charAt(0) + "." : first;
    }
}
