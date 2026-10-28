package com.marketwave.notification.application;

import com.marketwave.notification.application.NotificationRequest.EmailRequest;
import com.marketwave.notification.domain.Category;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * What each kind of news says, in the app and by email. Event consumers call one method per
 * fact; preferences and channels are the notifier's business.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ActivityNotifications {

    public static final String WELCOME = "WELCOME";
    public static final String AD_LIVE = "AD_LIVE";
    public static final String AD_REJECTED = "AD_REJECTED";
    public static final String AD_EXPIRED = "AD_EXPIRED";
    public static final String AD_TAKEN_DOWN = "AD_TAKEN_DOWN";
    public static final String SAVED_SEARCH_MATCH = "SAVED_SEARCH_MATCH";
    public static final String NEW_MESSAGE = "NEW_MESSAGE";
    public static final String SLOT_NEEDED = "SLOT_NEEDED";
    public static final String PAYMENT_SUCCEEDED = "PAYMENT_SUCCEEDED";
    public static final String PAYMENT_FAILED = "PAYMENT_FAILED";
    public static final String OUTBID = "OUTBID";
    public static final String AUCTION_WON = "AUCTION_WON";
    public static final String AUCTION_ENDED = "AUCTION_ENDED";
    public static final String PREORDER_REGISTERED = "PREORDER_REGISTERED";
    public static final String PREORDER_STAGE = "PREORDER_STAGE";
    public static final String PREORDER_DEPOSIT = "PREORDER_DEPOSIT";
    public static final String PREORDER_CLOSED = "PREORDER_CLOSED";
    public static final String PREORDER_NOTE = "PREORDER_NOTE";
    public static final String WANTED_MATCH = "WANTED_MATCH";
    public static final String WANTED_OFFER = "WANTED_OFFER";
    public static final String STATION_LIVE = "STATION_LIVE";
    public static final String STATION_REJECTED = "STATION_REJECTED";
    public static final String STATION_SUSPENDED = "STATION_SUSPENDED";
    public static final String BOOKING_REQUESTED = "BOOKING_REQUESTED";
    public static final String BOOKING_ANSWERED = "BOOKING_ANSWERED";
    public static final String BOOKING_CANCELLED = "BOOKING_CANCELLED";
    public static final String STATION_REVIEW = "STATION_REVIEW";
    public static final String RENTAL_LIVE = "RENTAL_LIVE";
    public static final String RENTAL_REJECTED = "RENTAL_REJECTED";
    public static final String RENTAL_SUSPENDED = "RENTAL_SUSPENDED";
    public static final String RENTAL_REQUESTED = "RENTAL_REQUESTED";
    public static final String RENTAL_ANSWERED = "RENTAL_ANSWERED";
    public static final String RENTAL_CANCELLED = "RENTAL_CANCELLED";
    public static final String RENTAL_COMPLETED = "RENTAL_COMPLETED";
    public static final String RENTAL_DEPOSIT = "RENTAL_DEPOSIT";
    public static final String RENTAL_REVIEW = "RENTAL_REVIEW";
    public static final String TRIP_BUS_LIVE = "TRIP_BUS_LIVE";
    public static final String TRIP_BUS_REJECTED = "TRIP_BUS_REJECTED";
    public static final String TRIP_BUS_SUSPENDED = "TRIP_BUS_SUSPENDED";
    public static final String TRIP_REQUESTED = "TRIP_REQUESTED";
    public static final String TRIP_QUOTED = "TRIP_QUOTED";
    public static final String TRIP_DECLINED = "TRIP_DECLINED";
    public static final String TRIP_CONFIRMED = "TRIP_CONFIRMED";
    public static final String TRIP_WITHDRAWN = "TRIP_WITHDRAWN";
    public static final String TRIP_COMPLETED = "TRIP_COMPLETED";
    public static final String TRIP_REVIEW = "TRIP_REVIEW";

    /** Booking times as people in Sri Lanka read them: "Wed 28 Oct, 10:00 AM". */
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.ENGLISH)
            .withZone(ZoneId.of("Asia/Colombo"));
    /** Rental days: "Sat 7 Nov". */
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private final Notifier notifier;
    private final NotificationProperties properties;

    public ActivityNotifications(Notifier notifier, NotificationProperties properties) {
        this.notifier = notifier;
        this.properties = properties;
    }

    public void welcome(UUID userId, String displayName, UUID eventId) {
        String name = firstName(displayName);
        notifier.notify(NotificationRequest.of(userId, Category.ACCOUNT, WELCOME,
                name == null ? "Welcome to MarketWave" : "Welcome to MarketWave, " + name,
                "Save a search to hear about new vehicles first, and message sellers straight from an ad.",
                "/vehicles", null), eventId);
    }

    /** A new customer of a dealer's website. */
    public void welcomeCustomer(UUID userId, String displayName, UUID eventId) {
        String name = firstName(displayName);
        notifier.notify(NotificationRequest.of(userId, Category.ACCOUNT, WELCOME,
                name == null ? "Welcome" : "Welcome, " + name,
                "Your pre-orders, messages and saved vehicles are all in your account.", "/account", null), eventId);
    }

    public void adLive(UUID ownerId, String title, String slug, String imageUrl, UUID eventId) {
        notifier.notify(NotificationRequest.of(ownerId, Category.LISTINGS, AD_LIVE, "Your ad is live: " + title,
                        "Buyers can now find it in search.", "/ads/" + slug, imageUrl)
                .withEmail(EmailRequest.immediate("Your ad is live: " + title, "Your ad is live",
                        "“" + title + "” passed review, and buyers can now find it.", "View your ad")), eventId);
    }

    public void adRejected(UUID ownerId, UUID adId, String title, String reason, UUID eventId) {
        String why = reason == null || reason.isBlank() ? "It does not meet our posting rules." : reason;
        notifier.notify(NotificationRequest.of(ownerId, Category.LISTINGS, AD_REJECTED, "Your ad needs changes: " + title,
                        why, "/seller/ads/" + adId, null)
                .withEmail(EmailRequest.immediate("Your ad needs changes: " + title, "Your ad needs a few changes",
                        "A moderator could not approve “" + title + "”: " + why + " Edit it and submit it again.",
                        "Edit your ad")), eventId);
    }

    public void adExpired(UUID ownerId, UUID adId, String title, UUID eventId) {
        notifier.notify(NotificationRequest.of(ownerId, Category.LISTINGS, AD_EXPIRED, "Your ad has expired: " + title,
                        "Renew it to show it to buyers again.", "/seller/ads/" + adId, null)
                .withEmail(EmailRequest.immediate("Your ad has expired: " + title, "Your ad has expired",
                        "“" + title + "” is no longer shown to buyers. Renew it to put it back in search.",
                        "Renew your ad")), eventId);
    }

    public void adTakenDown(UUID ownerId, String title, String reason, UUID eventId) {
        String why = reason == null || reason.isBlank() ? "It broke our posting rules." : reason;
        notifier.notify(NotificationRequest.of(ownerId, Category.LISTINGS, AD_TAKEN_DOWN, "Your ad was removed: " + title,
                        why, "/seller/ads", null)
                .withEmail(EmailRequest.immediate("Your ad was removed: " + title, "Your ad was removed",
                        "A moderator removed “" + title + "”: " + why, "Go to your ads")), eventId);
    }

    /** One in-app notification per match; by email, matches wait and go out together in a digest. */
    public void savedSearchMatch(UUID userId, String searchName, String adSlug, String adTitle, BigDecimal price,
                                 String currency, String city, String imageUrl, UUID eventId) {
        String priced = Money.format(price, currency);
        String title = priced == null ? adTitle : adTitle + " · " + priced;
        String body = "New match for “" + searchName + "”" + (city == null || city.isBlank() ? "" : " in " + city);
        notifier.notify(NotificationRequest.of(userId, Category.SAVED_SEARCHES, SAVED_SEARCH_MATCH, title, body,
                "/ads/" + adSlug, imageUrl).withEmail(EmailRequest.digest(title, body)), eventId);
    }

    /**
     * A message while the recipient was away: email only (chat has its own badge), at most one
     * per conversation per throttle window, and none if they had the app open when it arrived.
     */
    public void newMessage(UUID recipientId, UUID conversationId, String senderName, String adTitle, String preview,
                           boolean recipientConnected, UUID eventId) {
        if (recipientConnected) {
            return;
        }
        String sender = senderName == null || senderName.isBlank() ? "Someone" : senderName;
        notifier.notify(NotificationRequest.of(recipientId, Category.MESSAGES, NEW_MESSAGE,
                        sender + " sent you a message", preview, "/messages/" + conversationId, null)
                .withEmail(EmailRequest.immediate("New message from " + sender + " about " + adTitle,
                                sender + " sent you a message", "About " + adTitle + ": “" + preview + "”", "Reply")
                        .throttled("conversation:" + conversationId, properties.messageEmailThrottle())), eventId);
    }

    /** The free ads for the month are used up: publishing this one needs a paid slot. */
    public void slotNeeded(UUID ownerId, UUID adId, int categoryId, BigDecimal slotPrice, String currency, UUID eventId) {
        String price = Money.format(slotPrice, currency);
        String body = "You've used this month's free ads in this category. Publish it for " + price + ", or save with a pack.";
        notifier.notify(NotificationRequest.of(ownerId, Category.LISTINGS, SLOT_NEEDED, "Your ad needs a paid slot", body,
                        "/seller/billing?category=" + categoryId + "&ad=" + adId, null)
                .withEmail(EmailRequest.immediate("Your ad is waiting for a slot", "Your ad needs a paid slot", body,
                        "Buy a slot")), eventId);
    }

    public void paymentSucceeded(UUID userId, int quantity, BigDecimal amount, String currency, UUID eventId) {
        String what = quantity == 1 ? "1 ad slot" : quantity + " ad slots";
        String title = "Payment received: " + what;
        String body = "We received " + Money.format(amount, currency) + ". Ads waiting for a slot are on their way to review.";
        notifier.notify(NotificationRequest.of(userId, Category.PAYMENTS, PAYMENT_SUCCEEDED, title, body, "/seller/billing", null)
                .withEmail(EmailRequest.immediate(title, "Thanks for your payment", body, "See your slots")), eventId);
    }

    public void paymentFailed(UUID userId, BigDecimal amount, String currency, String reason, UUID eventId) {
        String body = "Your payment of " + Money.format(amount, currency) + " did not go through"
                + (reason == null || reason.isBlank() ? "." : ": " + reason + ".") + " Nothing was charged.";
        notifier.notify(NotificationRequest.of(userId, Category.PAYMENTS, PAYMENT_FAILED, "Payment didn't go through", body,
                        "/seller/billing", null)
                .withEmail(EmailRequest.immediate("Your payment didn't go through", "Payment didn't go through", body,
                        "Try again")), eventId);
    }

    /** Someone bid higher. Emails at most every 10 minutes per auction, however many times it happens. */
    public void outbid(UUID bidderId, UUID auctionId, String title, String slug, BigDecimal amount, String currency,
                       UUID eventId) {
        String body = "The highest bid is now " + Money.format(amount, currency) + ". Bid again before it ends.";
        notifier.notify(NotificationRequest.of(bidderId, Category.AUCTIONS, OUTBID, "You've been outbid on " + title, body,
                        "/ads/" + slug, null)
                .withEmail(EmailRequest.immediate("You've been outbid on " + title, "You've been outbid", body, "Bid again")
                        .throttled("auction:" + auctionId, Duration.ofMinutes(10))), eventId);
    }

    public void auctionWon(UUID winnerId, String title, String slug, BigDecimal amount, String currency, UUID eventId) {
        String body = "Your bid of " + Money.format(amount, currency) + " won. Message the seller to arrange the sale.";
        notifier.notify(NotificationRequest.of(winnerId, Category.AUCTIONS, AUCTION_WON, "You won the auction for " + title,
                        body, "/ads/" + slug, null)
                .withEmail(EmailRequest.immediate("You won the auction for " + title, "You won", body, "See the vehicle")),
                eventId);
    }

    /** How the seller's auction ended: sold, below the reserve, or without bids. */
    public void auctionEnded(UUID sellerId, String title, String slug, String outcome, BigDecimal amount, String currency,
                             int bidCount, UUID eventId) {
        String price = Money.format(amount, currency);
        String heading;
        String body;
        switch (outcome) {
            case "SOLD" -> {
                heading = "Your auction sold: " + title;
                body = "Sold for " + price + " after " + bidCount + (bidCount == 1 ? " bid" : " bids")
                        + ". The winner will message you to arrange the sale.";
            }
            case "RESERVE_NOT_MET" -> {
                heading = "Your auction ended below the reserve: " + title;
                body = "The highest bid was " + price + ". The ad stays live; you can run another auction.";
            }
            default -> {
                heading = "Your auction ended without bids: " + title;
                body = "The ad stays live; you can try again with a lower starting price.";
            }
        }
        notifier.notify(NotificationRequest.of(sellerId, Category.AUCTIONS, AUCTION_ENDED, heading, body, "/ads/" + slug, null)
                .withEmail(EmailRequest.immediate(heading, "Your auction has ended", body, "See the ad")), eventId);
    }

    /** A buyer registered for one of the dealer's pre-order vehicles; the last place gets its own heading. */
    public void preorderRegistered(UUID sellerId, UUID preorderId, String title, String buyerName, int registered,
                                   int places, UUID eventId) {
        String buyer = buyerName == null || buyerName.isBlank() ? "A buyer" : buyerName;
        boolean full = registered >= places;
        String heading = full ? "All " + places + " places taken: " + title : "New pre-order: " + title;
        String body = buyer + " registered (" + registered + " of " + places + " places)."
                + (full ? " Registration is now closed; raise the places to take more." : "");
        notifier.notify(NotificationRequest.of(sellerId, Category.RESERVATIONS, PREORDER_REGISTERED, heading, body,
                        "/preorders/" + preorderId, null)
                .withEmail(EmailRequest.immediate(heading, "Someone registered for your vehicle", body,
                        "See the registration")), eventId);
    }

    /** The dealer moved the buyer's pre-order to a stage; the last one means it's been handed over. */
    public void preorderStage(UUID buyerId, UUID preorderId, String title, String stage, String note, boolean completed,
                              UUID eventId) {
        String heading = completed ? "Your pre-order is complete: " + title : title + ": " + stage;
        String body = note != null && !note.isBlank() ? note
                : completed ? "The dealer has marked it " + stage.toLowerCase() + "." : "Your pre-order is now at \u201c" + stage + "\u201d.";
        notifier.notify(NotificationRequest.of(buyerId, Category.RESERVATIONS, PREORDER_STAGE, heading, body,
                        "/preorders/" + preorderId, null)
                .withEmail(EmailRequest.immediate(heading, "Your pre-order moved on", body, "See your pre-order")), eventId);
    }

    /** The dealer recorded a deposit the buyer paid them: the buyer gets a note of it. */
    public void preorderDeposit(UUID buyerId, UUID preorderId, String title, BigDecimal amount, String currency,
                                String paidOn, UUID eventId) {
        String heading = "Deposit recorded: " + title;
        String body = "The dealer recorded your deposit of " + Money.format(amount, currency)
                + (paidOn == null ? "." : ", paid on " + paidOn + ".");
        notifier.notify(NotificationRequest.of(buyerId, Category.RESERVATIONS, PREORDER_DEPOSIT, heading, body,
                        "/preorders/" + preorderId, null)
                .withEmail(EmailRequest.immediate(heading, heading, body, "See your pre-order")), eventId);
    }

    /** A registration ended: the dealer hears when a buyer cancels, the buyer when the dealer removes it. */
    public void preorderClosed(UUID recipientId, UUID preorderId, String title, String who, String reason,
                               boolean byBuyer, UUID eventId) {
        String heading = byBuyer ? (who == null || who.isBlank() ? "A buyer" : who) + " cancelled their pre-order"
                : "Your pre-order was removed: " + title;
        String body = (byBuyer ? "A place for " + title + " is free again." : "The dealer removed your registration.")
                + (reason == null || reason.isBlank() ? "" : " Reason: " + reason);
        notifier.notify(NotificationRequest.of(recipientId, Category.RESERVATIONS, PREORDER_CLOSED, heading, body,
                        "/preorders/" + preorderId, null)
                .withEmail(EmailRequest.immediate(heading, heading, body, "See the pre-order")), eventId);
    }

    /** A note in a pre-order's thread (or the dealer's message to everyone). Emails at most every 10 minutes per registration. */
    public void preorderNote(UUID recipientId, UUID preorderId, String title, String preview, UUID eventId) {
        String heading = "New message about " + title;
        notifier.notify(NotificationRequest.of(recipientId, Category.RESERVATIONS, PREORDER_NOTE, heading, preview,
                        "/preorders/" + preorderId, null)
                .withEmail(EmailRequest.immediate(heading, "A new message on your pre-order", "\u201c" + preview + "\u201d", "Reply")
                        .throttled("preorder:" + preorderId, Duration.ofMinutes(10))), eventId);
    }

    /**
     * A vehicle fits a buyer's wanted request. Offers from sellers are emailed straight away
     * (someone is waiting for an answer); automatic matches, like saved-search alerts, wait
     * for the digest.
     */
    public void wantedMatch(UUID buyerId, UUID requestId, String requestTitle, String adSlug, String adTitle,
                            BigDecimal price, String currency, String city, String imageUrl, boolean offered,
                            String message, UUID eventId) {
        String priced = Money.format(price, currency);
        String vehicle = priced == null ? adTitle : adTitle + " · " + priced;
        String where = city == null || city.isBlank() ? "" : " in " + city;
        String title = offered ? "A seller offered you " + vehicle : "A match for your wanted request: " + vehicle;
        String body = offered
                ? (message == null || message.isBlank() ? "For “" + requestTitle + "”" + where + "."
                   : "For “" + requestTitle + "”: “" + message + "”")
                : "It fits “" + requestTitle + "”" + where + ".";
        NotificationRequest request = NotificationRequest.of(buyerId, Category.WANTED, offered ? WANTED_OFFER : WANTED_MATCH,
                title, body, "/wanted/" + requestId, imageUrl);
        notifier.notify(offered
                ? request.withEmail(EmailRequest.immediate(title, "A seller has a vehicle for you", body, "See the vehicle"))
                : request.withEmail(EmailRequest.digest(title, body)), eventId);
    }

    /** An admin approved the owner's station: it's on the finder now. */
    public void stationLive(UUID ownerId, String name, String slug, UUID eventId) {
        String heading = "Your station is live: " + name;
        String body = "People can now find it on the station finder, book a time and leave reviews.";
        notifier.notify(NotificationRequest.of(ownerId, Category.STATIONS, STATION_LIVE, heading, body,
                        "/stations/" + slug, null)
                .withEmail(EmailRequest.immediate(heading, "Your station is live", body, "See your station")), eventId);
    }

    /** Turned down before it went live, or taken down after: the owner hears why, and where to fix it. */
    public void stationNotShown(UUID ownerId, UUID stationId, String name, String reason, boolean suspended, UUID eventId) {
        String heading = suspended ? "Your station was taken down: " + name : "Your station needs changes: " + name;
        String body = (reason == null || reason.isBlank() ? "" : "Reason: " + reason + " ")
                + (suspended ? "It no longer shows on the finder. Contact us if you think this is a mistake."
                   : "Fix it and send it for review again.");
        notifier.notify(NotificationRequest.of(ownerId, Category.STATIONS, suspended ? STATION_SUSPENDED : STATION_REJECTED,
                        heading, body, "/account/stations/" + stationId, null)
                .withEmail(EmailRequest.immediate(heading, suspended ? "Your station was taken down"
                        : "Your station needs changes", body, "Open your station")), eventId);
    }

    /** Someone asked for a time at the owner's station. */
    public void bookingRequested(UUID ownerId, UUID stationId, String stationName, String customerName,
                                 String serviceName, Instant startsAt, UUID eventId) {
        String who = customerName == null || customerName.isBlank() ? "A customer" : customerName;
        String heading = "New booking request: " + stationName;
        String body = who + " asked for " + (serviceName == null ? "a visit" : serviceName) + " on "
                + WHEN.format(startsAt) + ". Accept or decline it.";
        notifier.notify(NotificationRequest.of(ownerId, Category.STATIONS, BOOKING_REQUESTED, heading, body,
                        "/account/stations/" + stationId + "/bookings", null)
                .withEmail(EmailRequest.immediate(heading, "Someone wants to book a time", body, "Answer the request")),
                eventId);
    }

    /** The owner accepted or declined the customer's booking, perhaps with a message. */
    public void bookingAnswered(UUID customerId, String stationName, String serviceName, Instant startsAt, String message,
                                boolean accepted, UUID eventId) {
        String what = (serviceName == null ? "Your visit" : serviceName) + " on " + WHEN.format(startsAt);
        String heading = accepted ? "Booking confirmed at " + stationName : stationName + " can't take your booking";
        String body = (accepted ? what + " is booked." : what + " was declined.")
                + (message == null || message.isBlank() ? "" : " \u201c" + message + "\u201d");
        notifier.notify(NotificationRequest.of(customerId, Category.STATIONS, BOOKING_ANSWERED, heading, body,
                        "/account/bookings", null)
                .withEmail(EmailRequest.immediate(heading, accepted ? "Your booking is confirmed" : "Your booking was declined",
                        body, "See your bookings")), eventId);
    }

    /** The customer cancelled: the owner's bay is free again. */
    public void bookingCancelled(UUID ownerId, UUID stationId, String stationName, String customerName, Instant startsAt,
                                 UUID eventId) {
        String who = customerName == null || customerName.isBlank() ? "A customer" : customerName;
        String heading = who + " cancelled their booking";
        String body = WHEN.format(startsAt) + " at " + stationName + " is free again.";
        notifier.notify(NotificationRequest.of(ownerId, Category.STATIONS, BOOKING_CANCELLED, heading, body,
                        "/account/stations/" + stationId + "/bookings", null)
                .withEmail(EmailRequest.immediate(heading, heading, body, "See your bookings")), eventId);
    }

    /** A new review of the owner's station. Emailed in the digest: a reply can wait. */
    public void stationReviewed(UUID ownerId, UUID stationId, String stationName, String authorName, int rating,
                                String comment, UUID eventId) {
        String who = authorName == null || authorName.isBlank() ? "A customer" : authorName;
        String heading = "New " + rating + "-star review of " + stationName;
        String body = comment == null || comment.isBlank() ? who + " rated your station " + rating + " of 5."
                : who + ": \u201c" + comment + "\u201d";
        notifier.notify(NotificationRequest.of(ownerId, Category.STATIONS, STATION_REVIEW, heading, body,
                        "/account/stations/" + stationId + "/reviews", null)
                .withEmail(EmailRequest.digest(heading, body)), eventId);
    }

    /** An admin approved the owner's vehicle: it's on the rentals search now. */
    public void rentalLive(UUID ownerId, String title, String slug, UUID eventId) {
        String heading = "Your vehicle is up for rent: " + title;
        String body = "People can now find it in rentals and ask for days. We'll let you know about every request.";
        notifier.notify(NotificationRequest.of(ownerId, Category.RENTALS, RENTAL_LIVE, heading, body, "/rentals/" + slug, null)
                .withEmail(EmailRequest.immediate(heading, "Your vehicle is up for rent", body, "See your vehicle")), eventId);
    }

    /** Turned down before it went live, or taken down after. */
    public void rentalNotShown(UUID ownerId, UUID vehicleId, String title, String reason, boolean suspended, UUID eventId) {
        String heading = suspended ? "Your vehicle was taken down: " + title : "Your vehicle needs changes: " + title;
        String body = (reason == null || reason.isBlank() ? "" : "Reason: " + reason + " ")
                + (suspended ? "It no longer shows in rentals. Contact us if you think this is a mistake."
                   : "Fix it and send it for review again.");
        notifier.notify(NotificationRequest.of(ownerId, Category.RENTALS, suspended ? RENTAL_SUSPENDED : RENTAL_REJECTED,
                        heading, body, "/account/rentals/vehicles/" + vehicleId, null)
                .withEmail(EmailRequest.immediate(heading, suspended ? "Your vehicle was taken down" : "Your vehicle needs changes",
                        body, "Open your vehicle")), eventId);
    }

    /** Someone asked for days with the owner's vehicle. */
    public void rentalRequested(UUID ownerId, String title, String renterName, LocalDate from, LocalDate to,
                                boolean withDriver, BigDecimal total, UUID eventId) {
        String who = renterName == null || renterName.isBlank() ? "Someone" : renterName;
        String heading = "New rental request: " + title;
        String body = who + " asked for " + DAY.format(from) + " to " + DAY.format(to)
                + (withDriver ? ", with your driver" : ", without a driver")
                + (total == null ? "." : ", " + Money.format(total, "LKR") + ".") + " Accept or decline it.";
        notifier.notify(NotificationRequest.of(ownerId, Category.RENTALS, RENTAL_REQUESTED, heading, body,
                        "/account/rentals/requests", null)
                .withEmail(EmailRequest.immediate(heading, "Someone wants to rent your vehicle", body, "Answer the request")),
                eventId);
    }

    /** The owner accepted or declined the renter's request, perhaps with a message. */
    public void rentalAnswered(UUID renterId, String title, LocalDate from, LocalDate to, String message, BigDecimal deposit,
                               boolean accepted, UUID eventId) {
        String days = DAY.format(from) + " to " + DAY.format(to);
        String heading = accepted ? "Rental confirmed: " + title : "Your rental request was declined: " + title;
        String body = (accepted ? days + " are yours."
                + (deposit == null || deposit.signum() == 0 ? "" : " The owner asks for a deposit of " + Money.format(deposit, "LKR") + ".")
                : days + " didn't work for the owner.")
                + (message == null || message.isBlank() ? "" : " \u201c" + message + "\u201d");
        notifier.notify(NotificationRequest.of(renterId, Category.RENTALS, RENTAL_ANSWERED, heading, body,
                        "/account/rental-bookings", null)
                .withEmail(EmailRequest.immediate(heading, accepted ? "Your rental is confirmed" : "Your rental request was declined",
                        body, "See your rentals")), eventId);
    }

    /** The renter cancelled: the owner's days are free again. */
    public void rentalCancelled(UUID ownerId, String title, String renterName, LocalDate from, LocalDate to, UUID eventId) {
        String who = renterName == null || renterName.isBlank() ? "A renter" : renterName;
        String heading = who + " cancelled their rental";
        String body = DAY.format(from) + " to " + DAY.format(to) + " with " + title + " are free again.";
        notifier.notify(NotificationRequest.of(ownerId, Category.RENTALS, RENTAL_CANCELLED, heading, body,
                        "/account/rentals/requests", null)
                .withEmail(EmailRequest.immediate(heading, heading, body, "See your requests")), eventId);
    }

    /** The rental is over: ask the renter for a review. */
    public void rentalCompleted(UUID renterId, String title, UUID eventId) {
        String heading = "How was " + title + "?";
        String body = "Your rental is complete. A short review helps other renters, and the owner.";
        notifier.notify(NotificationRequest.of(renterId, Category.RENTALS, RENTAL_COMPLETED, heading, body,
                        "/account/rental-bookings", null)
                .withEmail(EmailRequest.immediate(heading, "Thanks for renting", body, "Write a review")), eventId);
    }

    /** The owner recorded the deposit the renter paid them: the renter gets a note of it. */
    public void rentalDeposit(UUID renterId, String title, BigDecimal amount, String paidOn, UUID eventId) {
        String heading = "Deposit recorded: " + title;
        String body = "The owner recorded your deposit of " + Money.format(amount, "LKR")
                + (paidOn == null ? "." : ", paid on " + paidOn + ".");
        notifier.notify(NotificationRequest.of(renterId, Category.RENTALS, RENTAL_DEPOSIT, heading, body,
                        "/account/rental-bookings", null)
                .withEmail(EmailRequest.immediate(heading, heading, body, "See your rentals")), eventId);
    }

    /** A new review of the owner's vehicle, in the digest. */
    public void rentalReviewed(UUID ownerId, String title, String authorName, int rating, String comment, UUID eventId) {
        String who = authorName == null || authorName.isBlank() ? "A renter" : authorName;
        String heading = "New " + rating + "-star review of " + title;
        String body = comment == null || comment.isBlank() ? who + " rated it " + rating + " of 5."
                : who + ": \u201c" + comment + "\u201d";
        notifier.notify(NotificationRequest.of(ownerId, Category.RENTALS, RENTAL_REVIEW, heading, body,
                        "/account/rentals/requests", null)
                .withEmail(EmailRequest.digest(heading, body)), eventId);
    }

    // ── Trips (the trip planner: operators' buses, travellers' trips) ─────────────────────

    /** An admin approved the operator's bus: travellers can ask it for trips. */
    public void tripBusLive(UUID ownerId, String name, String slug, UUID eventId) {
        String heading = "Your bus is taking trips: " + name;
        String body = "Travellers can now find it and ask it for their trips. We'll let you know about every request.";
        notifier.notify(NotificationRequest.of(ownerId, Category.TRIPS, TRIP_BUS_LIVE, heading, body, "/trips/buses/" + slug, null)
                .withEmail(EmailRequest.immediate(heading, "Your bus is taking trips", body, "See your bus")), eventId);
    }

    /** Turned down before it went live, or taken down after. */
    public void tripBusNotShown(UUID ownerId, UUID busId, String name, String reason, boolean suspended, UUID eventId) {
        String heading = suspended ? "Your bus was taken down: " + name : "Your bus needs changes: " + name;
        String body = (reason == null || reason.isBlank() ? "" : "Reason: " + reason + " ")
                + (suspended ? "It no longer shows to travellers. Contact us if you think this is a mistake."
                   : "Fix it and send it for review again.");
        notifier.notify(NotificationRequest.of(ownerId, Category.TRIPS, suspended ? TRIP_BUS_SUSPENDED : TRIP_BUS_REJECTED,
                        heading, body, "/account/rentals/buses/" + busId, null)
                .withEmail(EmailRequest.immediate(heading, suspended ? "Your bus was taken down" : "Your bus needs changes",
                        body, "Open your bus")), eventId);
    }

    /** A traveller asked the operator's bus for their trip: the operator sees the schedule and quotes. */
    public void tripRequested(UUID ownerId, UUID requestId, String busName, String travellerName, String tripTitle,
                              LocalDate from, LocalDate to, int groupSize, int distanceKm, UUID eventId) {
        String who = travellerName == null || travellerName.isBlank() ? "A traveller" : travellerName;
        String heading = "Trip request for " + busName;
        String body = who + " asks for " + days(from, to) + ": " + quoted(tripTitle) + ", " + groupSize
                + (groupSize == 1 ? " person" : " people") + ", about " + distanceKm + " km. Send your price or decline.";
        notifier.notify(NotificationRequest.of(ownerId, Category.TRIPS, TRIP_REQUESTED, heading, body,
                        "/account/rentals/trip-requests/" + requestId, null)
                .withEmail(EmailRequest.immediate(heading, "A traveller wants your bus", body, "See the trip")), eventId);
    }

    /** The operator sent their price for the traveller's trip. */
    public void tripQuoted(UUID travellerId, UUID tripId, String busName, String tripTitle, BigDecimal amount, String message,
                           UUID eventId) {
        String heading = busName + " quoted " + Money.format(amount, "LKR");
        String body = "For " + quoted(tripTitle) + "." + (message == null || message.isBlank() ? "" : " \u201c" + message + "\u201d")
                + " Confirm it to book the bus.";
        notifier.notify(NotificationRequest.of(travellerId, Category.TRIPS, TRIP_QUOTED, heading, body, "/account/trips/" + tripId, null)
                .withEmail(EmailRequest.immediate(heading, "You have a price for your trip", body, "See your trip")), eventId);
    }

    /** The operator can't take the trip. */
    public void tripDeclined(UUID travellerId, UUID tripId, String busName, String tripTitle, String message, UUID eventId) {
        String heading = busName + " can't take your trip";
        String body = quoted(tripTitle) + (message == null || message.isBlank() ? "." : ": \u201c" + message + "\u201d")
                + " Ask another bus.";
        notifier.notify(NotificationRequest.of(travellerId, Category.TRIPS, TRIP_DECLINED, heading, body, "/account/trips/" + tripId, null)
                .withEmail(EmailRequest.immediate(heading, heading, body, "Find another bus")), eventId);
    }

    /** The traveller took the operator's price: the bus is booked for those days. */
    public void tripConfirmed(UUID ownerId, UUID requestId, String busName, String tripTitle, String travellerName, LocalDate from,
                              LocalDate to, BigDecimal amount, UUID eventId) {
        String who = travellerName == null || travellerName.isBlank() ? "The traveller" : travellerName;
        String heading = "Trip confirmed: " + busName + ", " + days(from, to);
        String body = who + " confirmed " + quoted(tripTitle) + (amount == null ? "." : " at " + Money.format(amount, "LKR") + ".")
                + " The days are booked on your bus's calendar.";
        notifier.notify(NotificationRequest.of(ownerId, Category.TRIPS, TRIP_CONFIRMED, heading, body,
                        "/account/rentals/trip-requests/" + requestId, null)
                .withEmail(EmailRequest.immediate(heading, "A trip is confirmed", body, "See the trip")), eventId);
    }

    /** The traveller no longer wants the bus: a waiting request, or a confirmed trip called off. */
    public void tripWithdrawn(UUID ownerId, String busName, String tripTitle, String travellerName, boolean wasConfirmed,
                              UUID eventId) {
        String who = travellerName == null || travellerName.isBlank() ? "The traveller" : travellerName;
        String heading = wasConfirmed ? who + " called off their trip" : who + " withdrew their trip request";
        String body = quoted(tripTitle) + " with " + busName
                + (wasConfirmed ? ": its days are free again." : " is no longer waiting for your answer.");
        notifier.notify(NotificationRequest.of(ownerId, Category.TRIPS, TRIP_WITHDRAWN, heading, body,
                        "/account/rentals/trip-requests", null)
                .withEmail(wasConfirmed ? EmailRequest.immediate(heading, heading, body, "See your trips")
                        : EmailRequest.digest(heading, body)), eventId);
    }

    /** The trip is done: ask the traveller for a review of the bus and its crew. */
    public void tripCompleted(UUID travellerId, UUID tripId, String busName, UUID eventId) {
        String heading = "How was your trip with " + busName + "?";
        String body = "A short review of the bus and its crew helps other travellers, and the operator.";
        notifier.notify(NotificationRequest.of(travellerId, Category.TRIPS, TRIP_COMPLETED, heading, body, "/account/trips/" + tripId, null)
                .withEmail(EmailRequest.immediate(heading, "Thanks for travelling", body, "Write a review")), eventId);
    }

    /** A new review of the operator's bus, in the digest. */
    public void tripReviewed(UUID ownerId, String busName, String authorName, int rating, String comment, UUID eventId) {
        String who = authorName == null || authorName.isBlank() ? "A traveller" : authorName;
        String heading = "New " + rating + "-star review of " + busName;
        String body = comment == null || comment.isBlank() ? who + " rated it " + rating + " of 5."
                : who + ": \u201c" + comment + "\u201d";
        notifier.notify(NotificationRequest.of(ownerId, Category.TRIPS, TRIP_REVIEW, heading, body,
                        "/account/rentals/trip-requests", null)
                .withEmail(EmailRequest.digest(heading, body)), eventId);
    }

    private static String days(LocalDate from, LocalDate to) {
        return from.equals(to) ? DAY.format(from) : DAY.format(from) + " to " + DAY.format(to);
    }

    private static String quoted(String title) {
        return "\u201c" + (title == null || title.isBlank() ? "their trip" : title) + "\u201d";
    }

    private static String firstName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return null;
        }
        return displayName.strip().split("\\s+")[0];
    }
}
