package com.marketwave.commerce.infrastructure.messaging;

import com.marketwave.commerce.application.PreorderService;
import com.marketwave.commerce.application.port.ListingDirectory;
import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.time.YearMonth;
import java.util.UUID;

/**
 * Keeps commerce-service's copy of listings (who owns which ad, whether it is live, and whether
 * it is a dealer's pre-order) for auctions and pre-orders. Its own consumer group, separate from the slot saga's: a new group
 * starts at the beginning of the topic, so the copy fills itself from the whole history, and
 * rebuilding it never replays slot decisions.
 */
@Component
public class ListingCopyConsumer extends IdempotentEventHandler {

    private final ListingDirectory listings;
    private final PreorderService preorders;

    public ListingCopyConsumer(EventHandlerSupport support, ListingDirectory listings, PreorderService preorders) {
        super(support);
        this.listings = listings;
        this.preorders = preorders;
    }

    @KafkaListener(topics = Topics.LISTING_EVENTS, groupId = "${spring.application.name}-listing-copy",
            containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "commerce.listing-copy";
    }

    @Override
    protected void apply(EventEnvelope event) {
        JsonNode payload = event.payload();
        switch (event.eventType()) {
            case "ListingPublished", "ListingUpdated" -> {
                if (payload.hasNonNull("listing")) {
                    ListingDirectory.Listing listing = listing(payload.get("listing"));
                    if (listings.live(listing, event.occurredAt()) && listing.preOrder()) {
                        // So result cards show the places from the moment the pre-order is live.
                        preorders.preOrderLive(listing.adId());
                    }
                }
            }
            case "ListingUnpublished", "ListingRemoved" -> listings.notLive(uuid(payload, "adId"), event.occurredAt());
            default -> {
                // Submissions and rejections happen before an ad is live.
            }
        }
    }

    private static ListingDirectory.Listing listing(JsonNode snapshot) {
        JsonNode price = snapshot.get("price");
        String arrival = text(snapshot, "expectedArrival");
        return new ListingDirectory.Listing(uuid(snapshot, "adId"), uuid(snapshot, "ownerId"), uuid(snapshot, "storeId"),
                text(snapshot, "title"), text(snapshot, "slug"), price == null || price.isNull() ? null : price.decimalValue(),
                text(snapshot, "currency"), text(snapshot, "coverImageUrl"), true,
                "PRE_ORDER".equals(text(snapshot, "availability")), arrival == null ? null : YearMonth.parse(arrival).atDay(1));
    }

    private static UUID uuid(JsonNode payload, String field) {
        String value = text(payload, field);
        return value == null || value.isBlank() ? null : UUID.fromString(value);
    }

    private static String text(JsonNode payload, String field) {
        JsonNode value = payload.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }
}
