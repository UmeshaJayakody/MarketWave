package com.marketwave.notification.application;

import com.marketwave.notification.application.NotificationRequest.EmailRequest;
import com.marketwave.notification.domain.Category;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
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

    private static String firstName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return null;
        }
        return displayName.strip().split("\\s+")[0];
    }
}
