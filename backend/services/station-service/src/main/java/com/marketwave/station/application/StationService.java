package com.marketwave.station.application;

import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.station.application.StationViews.ChargerView;
import com.marketwave.station.application.StationViews.HoursView;
import com.marketwave.station.application.StationViews.OfferView;
import com.marketwave.station.application.StationViews.OwnedStation;
import com.marketwave.station.application.StationViews.PendingStation;
import com.marketwave.station.application.StationViews.RatingView;
import com.marketwave.station.application.StationViews.ServiceView;
import com.marketwave.station.application.StationViews.StationDetail;
import com.marketwave.station.application.StationViews.StationSummary;
import com.marketwave.station.domain.Booking;
import com.marketwave.station.domain.BookingRepository;
import com.marketwave.station.domain.OfferRepository;
import com.marketwave.station.domain.ReviewRepository;
import com.marketwave.station.domain.Station;
import com.marketwave.station.domain.StationProfile;
import com.marketwave.station.domain.StationRepository;
import com.marketwave.station.domain.StationStatus;
import com.marketwave.station.domain.event.StationApproved;
import com.marketwave.station.domain.event.StationRejected;
import com.marketwave.station.domain.event.StationSuspended;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Stations: owners create and edit them; an admin approves each new one once; anyone reads the
 * approved ones. Owners see their own whatever the status.
 */
@Service
public class StationService {

    private final StationRepository stations;
    private final OfferRepository offers;
    private final ReviewRepository reviews;
    private final BookingRepository bookings;
    private final DomainEventPublisher events;
    private final Clock clock;

    public StationService(StationRepository stations, OfferRepository offers, ReviewRepository reviews,
                          BookingRepository bookings, DomainEventPublisher events, Clock clock) {
        this.stations = stations;
        this.offers = offers;
        this.reviews = reviews;
        this.bookings = bookings;
        this.events = events;
        this.clock = clock;
    }

    // ── Owners ──────────────────────────────────────────────────────────────────────────

    /** A new station, sent for an admin's approval. */
    @Transactional
    public OwnedStation create(AuthenticatedUser owner, StationProfile profile) {
        Station station = Station.create(owner.id(), slugOf(profile.name() + " " + profile.city()), profile, clock.instant());
        return OwnedStation.of(stations.save(station));
    }

    /**
     * The owner's edit. {@code version} is the one they started from: if the station changed in
     * between (another tab, a moderator), the edit is refused rather than silently overwriting.
     */
    @Transactional
    public OwnedStation update(AuthenticatedUser owner, UUID stationId, long version, StationProfile profile) {
        Station station = owned(owner, stationId);
        if (station.getVersion() != version) {
            throw new ConflictException("STATION_CHANGED", "This station changed since you opened it. Reload and try again.");
        }
        station.update(profile);
        stations.flush();
        return OwnedStation.of(station);
    }

    /** After a rejection: back to the admins. */
    @Transactional
    public OwnedStation resubmit(AuthenticatedUser owner, UUID stationId) {
        Station station = owned(owner, stationId);
        station.resubmit(clock.instant());
        return OwnedStation.of(station);
    }

    @Transactional(readOnly = true)
    public List<StationSummary> mine(AuthenticatedUser owner) {
        Instant now = clock.instant();
        return stations.findByOwnerIdOrderByCreatedAtDesc(owner.id()).stream()
                .map(station -> new StationSummary(station.getId(), station.getSlug(), station.getName(), station.getCity(),
                        station.getTypes(), station.getStatus(), station.getStatusReason(), station.getRatingAverage(),
                        station.getRatingCount(), bookings.findForStation(station.getId(),
                                List.of(Booking.Status.REQUESTED), now, Limit.of(100)).size()))
                .toList();
    }

    @Transactional(readOnly = true)
    public OwnedStation manage(AuthenticatedUser owner, UUID stationId) {
        return OwnedStation.of(owned(owner, stationId));
    }

    /** The owner's station, or a 404 for anyone else's (a 403 would confirm it exists). */
    Station owned(AuthenticatedUser user, UUID stationId) {
        Station station = stations.findById(stationId).orElseThrow(() -> new NotFoundException("Station", stationId));
        if (!station.isOwnedBy(user.id())) {
            throw new NotFoundException("Station", stationId);
        }
        return station;
    }

    // ── Everyone ────────────────────────────────────────────────────────────────────────

    /** A station's public page. Not approved: only its owner (and staff) may look, to preview it. */
    @Transactional(readOnly = true)
    public StationDetail detail(String slug, AuthenticatedUser viewer) {
        Station station = stations.findBySlug(slug).orElseThrow(() -> new NotFoundException("Station", slug));
        boolean mayPreview = viewer != null && (station.isOwnedBy(viewer.id()) || viewer.isStaff());
        if (!station.isVisible() && !mayPreview) {
            throw new NotFoundException("Station", slug);
        }
        Instant now = clock.instant();
        LocalDate today = now.atZone(Station.ZONE).toLocalDate();
        return new StationDetail(station.getId(), station.getSlug(), station.getName(), station.getDescription(),
                station.getTypes(), station.getPhone(), station.getWhatsapp(), station.getAddress(), station.getCity(),
                station.getLatitude(), station.getLongitude(), station.getLogoUrl(), station.getCoverUrl(),
                station.getPhotos(), station.getServices().stream().map(ServiceView::of).toList(),
                station.getChargers().stream().map(ChargerView::of).toList(),
                station.getHours().stream().map(HoursView::of).toList(), station.isOpenAt(now), station.isBookingsOpen(),
                station.getSlotMinutes(), rating(station), offers.findCurrent(station.getId(), today).stream()
                        .filter(offer -> offer.isActiveOn(today)).map(offer -> OfferView.of(offer, today)).toList(),
                station.getOwnerId());
    }

    private RatingView rating(Station station) {
        Map<Integer, Long> stars = new TreeMap<>();
        for (int star = 1; star <= 5; star++) {
            stars.put(star, 0L);
        }
        for (Object[] row : reviews.countByStars(station.getId())) {
            stars.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
        }
        return new RatingView(station.getRatingAverage(), station.getRatingCount(), stars);
    }

    // ── Staff ───────────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<PendingStation> pending() {
        return stations.findByStatusOrderBySubmittedAtAsc(StationStatus.PENDING, Limit.of(100)).stream()
                .map(station -> new PendingStation(station.getId(), station.getSlug(), station.getName(), station.getCity(),
                        station.getAddress(), station.getTypes(), station.getPhone(), station.getDescription(),
                        station.getCoverUrl(), station.getLatitude(), station.getLongitude(), station.getOwnerId(),
                        station.getSubmittedAt()))
                .toList();
    }

    @Transactional
    public OwnedStation approve(UUID stationId) {
        Station station = find(stationId);
        station.approve(clock.instant());
        events.publish(Topics.STATION_EVENTS, new StationApproved(station.getId(), station.getOwnerId(), station.getName(),
                station.getSlug()));
        return OwnedStation.of(station);
    }

    @Transactional
    public OwnedStation reject(UUID stationId, String reason) {
        Station station = find(stationId);
        station.reject(reason);
        events.publish(Topics.STATION_EVENTS, new StationRejected(station.getId(), station.getOwnerId(), station.getName(),
                station.getStatusReason()));
        return OwnedStation.of(station);
    }

    @Transactional
    public OwnedStation suspend(UUID stationId, String reason) {
        Station station = find(stationId);
        station.suspend(reason);
        events.publish(Topics.STATION_EVENTS, new StationSuspended(station.getId(), station.getOwnerId(), station.getName(),
                station.getStatusReason()));
        return OwnedStation.of(station);
    }

    @Transactional
    public OwnedStation reinstate(UUID stationId) {
        Station station = find(stationId);
        station.reinstate();
        return OwnedStation.of(station);
    }

    private Station find(UUID stationId) {
        return stations.findById(stationId).orElseThrow(() -> new NotFoundException("Station", stationId));
    }

    /** "Lanka Auto Care Kandy" -> "lanka-auto-care-kandy" (the station's ID is added after it). */
    static String slugOf(String text) {
        String plain = Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (plain.length() > 70) {
            plain = plain.substring(0, 70).replaceAll("-+$", "");
        }
        return plain.isEmpty() ? "station" : plain;
    }
}
