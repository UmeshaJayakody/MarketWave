package com.marketwave.station.application;

import com.marketwave.station.domain.Booking;
import com.marketwave.station.domain.Charger;
import com.marketwave.station.domain.Connector;
import com.marketwave.station.domain.Offer;
import com.marketwave.station.domain.OpeningHours;
import com.marketwave.station.domain.Review;
import com.marketwave.station.domain.ServiceItem;
import com.marketwave.station.domain.Station;
import com.marketwave.station.domain.StationStatus;
import com.marketwave.station.domain.StationType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What the API returns: read models built from the entities, so no entity leaves the service layer. */
public final class StationViews {

    private StationViews() {
    }

    /** A station in the finder's list and on its map. */
    public record StationCard(UUID id, String slug, String name, Set<StationType> types, String city, String coverUrl,
                              String logoUrl, double latitude, double longitude, Double distanceKm,
                              BigDecimal ratingAverage, int ratingCount, boolean openNow, boolean hasOffer,
                              List<Connector> connectors, BigDecimal maxPowerKw) {
    }

    public record SearchResult(List<StationCard> items, int page, boolean hasMore) {
    }

    /** Approved stations in numbers, for the station pages and the home page. */
    public record StationStats(ChargingStats charging, ServiceStats service) {
    }

    /** Charging stations, their chargers (plugs) and towns, and each connector's count and top power. */
    public record ChargingStats(long stations, long chargers, BigDecimal maxPowerKw, long towns,
                                List<ConnectorStats> connectors) {
    }

    public record ConnectorStats(Connector connector, long stations, long chargers, BigDecimal maxPowerKw) {
    }

    /**
     * Service and wash stations ({@code stations} counts each once), how many do each, take bookings
     * and have an offer running today, and their towns.
     */
    public record ServiceStats(long stations, long service, long wash, long bookable, long withOffers, long towns) {
    }

    public record ServiceView(String key, String name, String description, BigDecimal price, Integer minutes) {
        static ServiceView of(ServiceItem item) {
            return new ServiceView(item.getKey(), item.getName(), item.getDescription(), item.getPrice(), item.getMinutes());
        }
    }

    public record ChargerView(Connector connector, BigDecimal powerKw, int howMany) {
        static ChargerView of(Charger charger) {
            return new ChargerView(charger.getConnector(), charger.getPowerKw(), charger.getHowMany());
        }
    }

    /** @param day "MON".."SUN"; times as "08:30" */
    public record HoursView(String day, String opens, String closes) {
        static HoursView of(OpeningHours hours) {
            return new HoursView(OpeningHours.code(hours.getDay()), hours.getOpens().toString(), hours.getCloses().toString());
        }
    }

    public record OfferView(UUID id, String title, String description, String priceLabel, String imageUrl,
                            LocalDate startsOn, LocalDate endsOn, boolean active) {
        static OfferView of(Offer offer, LocalDate today) {
            return new OfferView(offer.getId(), offer.getTitle(), offer.getDescription(), offer.getPriceLabel(),
                    offer.getImageUrl(), offer.getStartsOn(), offer.getEndsOn(), offer.isActiveOn(today));
        }
    }

    /** @param stars how many reviews give 1..5 stars */
    public record RatingView(BigDecimal average, int count, Map<Integer, Long> stars) {
    }

    /** A station's public page. */
    public record StationDetail(UUID id, String slug, String name, String description, Set<StationType> types,
                                String phone, String whatsapp, String address, String city, double latitude,
                                double longitude, String logoUrl, String coverUrl, List<String> photos,
                                List<ServiceView> services, List<ChargerView> chargers, List<HoursView> hours,
                                boolean openNow, boolean bookingsOpen, int slotMinutes, RatingView rating,
                                List<OfferView> offers, UUID ownerId) {
    }

    /** The owner's view: everything they can edit, plus where it stands. */
    public record OwnedStation(UUID id, String slug, String name, String description, Set<StationType> types,
                               String phone, String whatsapp, String address, String city, double latitude,
                               double longitude, String logoUrl, String coverUrl, List<String> photos,
                               List<ServiceView> services, List<ChargerView> chargers, List<HoursView> hours, int bays,
                               boolean bookingsOpen, int slotMinutes, StationStatus status, String statusReason,
                               BigDecimal ratingAverage, int ratingCount, Instant submittedAt, Instant approvedAt,
                               long version) {
        static OwnedStation of(Station station) {
            return new OwnedStation(station.getId(), station.getSlug(), station.getName(), station.getDescription(),
                    station.getTypes(), station.getPhone(), station.getWhatsapp(), station.getAddress(), station.getCity(),
                    station.getLatitude(), station.getLongitude(), station.getLogoUrl(), station.getCoverUrl(),
                    station.getPhotos(), station.getServices().stream().map(ServiceView::of).toList(),
                    station.getChargers().stream().map(ChargerView::of).toList(),
                    station.getHours().stream().map(HoursView::of).toList(), station.getBays(), station.isBookingsOpen(),
                    station.getSlotMinutes(), station.getStatus(), station.getStatusReason(), station.getRatingAverage(),
                    station.getRatingCount(), station.getSubmittedAt(), station.getApprovedAt(), station.getVersion());
        }
    }

    /** One of the owner's stations in their list. */
    public record StationSummary(UUID id, String slug, String name, String city, Set<StationType> types,
                                 StationStatus status, String statusReason, BigDecimal ratingAverage, int ratingCount,
                                 long waitingBookings) {
    }

    /** @param mine the viewer wrote it */
    public record ReviewView(UUID id, String authorName, int rating, String comment, String reply, Instant repliedAt,
                             Instant createdAt, Instant updatedAt, boolean mine) {
        static ReviewView of(Review review, UUID viewerId) {
            return new ReviewView(review.getId(), review.getAuthorName(), review.getRating(), review.getComment(),
                    review.getReply(), review.getRepliedAt(), review.getCreatedAt(), review.getUpdatedAt(),
                    review.getAuthorId().equals(viewerId));
        }
    }

    public record ReviewPage(List<ReviewView> items, int page, boolean hasMore, ReviewView mine) {
    }

    /** One booking, for its customer or the station's owner. */
    public record BookingView(UUID id, UUID stationId, String stationName, String stationSlug, String customerName,
                              String customerPhone, String customerEmail, String serviceName, Instant startsAt,
                              String note, Booking.Status status, String ownerMessage, Instant createdAt) {
        static BookingView of(Booking booking, Station station) {
            return new BookingView(booking.getId(), booking.getStationId(), station.getName(), station.getSlug(),
                    booking.getCustomerName(), booking.getCustomerPhone(), booking.getCustomerEmail(),
                    booking.getServiceName(), booking.getStartsAt(), booking.getNote(), booking.getStatus(),
                    booking.getOwnerMessage(), booking.getCreatedAt());
        }
    }

    /** A time customers can ask for; full when accepted bookings fill every bay. */
    public record SlotView(Instant startsAt, boolean available) {
    }

    /** A station waiting for an admin, with what they need to judge it. */
    public record PendingStation(UUID id, String slug, String name, String city, String address, Set<StationType> types,
                                 String phone, String description, String coverUrl, double latitude, double longitude,
                                 UUID ownerId, Instant submittedAt) {
    }

    public record ReportView(UUID id, UUID reviewId, String stationName, String stationSlug, String authorName,
                             int rating, String comment, String reason, String note, Instant createdAt) {
    }
}
