package com.marketwave.listing.domain.moderation;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** The built-in moderation rules. */
public final class Checks {

    private Checks() {
    }

    private static String text(ModerationSubject subject) {
        return (subject.title() + " " + (subject.description() == null ? "" : subject.description())).toLowerCase(Locale.ROOT);
    }

    /** Illegal or clearly fraudulent offers are rejected outright. */
    public static final class ProhibitedContent extends ModerationCheck {

        private static final List<String> BLOCKED = List.of(
                "stolen", "without documents", "no documents", "fake documents", "chassis number changed",
                "send advance", "advance payment only", "western union only");

        @Override
        protected Optional<Finding> inspect(ModerationSubject subject) {
            return blockedPhrase(text(subject)).map(phrase -> Finding.block(
                    "PROHIBITED_CONTENT", "The ad contains wording we do not allow (“" + phrase + "”)."));
        }

        /** The first phrase in the text that is not allowed, if any. */
        public static Optional<String> blockedPhrase(String text) {
            String lower = text == null ? "" : text.toLowerCase(Locale.ROOT);
            return BLOCKED.stream().filter(lower::contains).findFirst();
        }
    }

    /**
     * Phone numbers, emails or links in the text bypass in-app chat (where scams can be
     * reported) and are a common spam pattern, so a moderator takes a look.
     */
    public static final class ContactDetailsInText extends ModerationCheck {

        @Override
        protected Optional<Finding> inspect(ModerationSubject subject) {
            if (ContactDetails.present(text(subject))) {
                return Optional.of(Finding.flag("CONTACT_DETAILS_IN_TEXT",
                        "Remove phone numbers, emails or links from the title and description; use the contact settings instead."));
            }
            return Optional.empty();
        }
    }

    /** A price far below anything realistic is the classic bait for advance-payment scams. */
    public static final class ImplausiblePrice extends ModerationCheck {

        /** Lowest believable LKR price per category ID (cars, SUVs, vans, cabs, motorcycles, three-wheelers, lorries, buses). */
        private static final Map<Integer, BigDecimal> LKR_FLOOR = Map.of(
                1, new BigDecimal("500000"), 2, new BigDecimal("1000000"), 3, new BigDecimal("800000"),
                4, new BigDecimal("1000000"), 5, new BigDecimal("40000"), 6, new BigDecimal("300000"),
                7, new BigDecimal("800000"), 8, new BigDecimal("1500000"));

        @Override
        protected Optional<Finding> inspect(ModerationSubject subject) {
            if (!"LKR".equals(subject.currency()) || subject.price().signum() == 0) {
                return Optional.empty();
            }
            BigDecimal floor = LKR_FLOOR.get(subject.categoryId());
            if (floor != null && subject.price().compareTo(floor) < 0) {
                return Optional.of(Finding.flag("PRICE_TOO_LOW", "The price is unusually low for this kind of vehicle."));
            }
            return Optional.empty();
        }
    }

    /**
     * The AI scam check (run before moderation, outside the transaction) saw warning signs:
     * advance payments, a seller abroad, pressure to pay quickly. Models make mistakes, so this
     * only ever sends the ad to a person; it never rejects one.
     */
    public static final class AiScamSignal extends ModerationCheck {

        @Override
        protected Optional<Finding> inspect(ModerationSubject subject) {
            ScamSignal signal = subject.scamSignal();
            if (signal == null || signal.risk() != ScamSignal.Risk.HIGH) {
                return Optional.empty();
            }
            String why = signal.reason() == null || signal.reason().isBlank() ? "" : " " + signal.reason().strip();
            return Optional.of(Finding.flag("AI_SCAM_SIGNAL", "Our automatic scam check had concerns." + why));
        }
    }

    /** The same seller already has a near-identical ad live or pending. */
    public static final class DuplicateListing extends ModerationCheck {

        @Override
        protected Optional<Finding> inspect(ModerationSubject subject) {
            return subject.similarAdExists()
                    ? Optional.of(Finding.flag("POSSIBLE_DUPLICATE", "You already have a very similar ad."))
                    : Optional.empty();
        }
    }

    /** New sellers' first ad is always reviewed by a person; after that, clean ads publish instantly. */
    public static final class FirstListingBySeller extends ModerationCheck {

        @Override
        protected Optional<Finding> inspect(ModerationSubject subject) {
            return subject.approvedAdsBySeller() == 0
                    ? Optional.of(Finding.flag("NEW_SELLER", "First ads from new sellers are reviewed by our team."))
                    : Optional.empty();
        }
    }
}
