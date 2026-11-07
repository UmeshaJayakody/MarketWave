package com.marketwave.search.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.error.RateLimitedException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.search.application.CompareViews.AdFacts;
import com.marketwave.search.application.CompareViews.CompareView;
import com.marketwave.search.application.CompareViews.PopularComparison;
import com.marketwave.search.application.CompareViews.PopularSide;
import com.marketwave.search.application.CompareViews.WriteUpState;
import com.marketwave.search.application.PriceInsights.AdPriceInsight;
import com.marketwave.search.application.port.AdLookup;
import com.marketwave.search.application.port.ComparisonStore;
import com.marketwave.search.application.port.ComparisonStore.Status;
import com.marketwave.search.application.port.ComparisonStore.Stored;
import com.marketwave.search.application.port.ComparisonWriter;
import com.marketwave.search.application.port.SearchIndex;
import com.marketwave.search.application.port.VisitorLimits;
import com.marketwave.search.domain.AdDocument;
import com.marketwave.search.domain.SearchCriteria;
import com.marketwave.search.domain.SearchHit;
import com.marketwave.search.domain.SortOrder;
import com.marketwave.search.domain.compare.ClaimCheck;
import com.marketwave.search.domain.compare.ComparedAd;
import com.marketwave.search.domain.compare.Differences;
import com.marketwave.search.domain.compare.Differences.Difference;
import com.marketwave.search.domain.compare.Pair;
import com.marketwave.search.domain.compare.WriteUp;
import com.marketwave.search.domain.compare.WriteUpGrounding;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * Comparisons of two vehicles listed on MarketWave: their facts side by side (always read live),
 * the differences worked out in code, and an AI write-up of which is the better buy, stored for a
 * month per pair and shared by everyone who opens that pair. A write-up is written once, in the
 * background, however many people open a new pair at once (the stored row is the lock), and again
 * when either ad changes, when a month has passed, or after enough reports.
 */
@Service
public class ComparisonService {

    private static final Logger log = LoggerFactory.getLogger(ComparisonService.class);

    /** Raise when the instructions change: write-ups from older instructions are written again. */
    static final int PROMPT_VERSION = 1;
    static final Duration KEEP_FOR = Duration.ofDays(30);
    /** A write-up still "generating" after this is taken to have died with its replica. */
    static final Duration STUCK_AFTER = Duration.ofMinutes(5);
    /** A failed write-up is tried again after this, so a failing model isn't asked on every view. */
    static final Duration RETRY_FAILED_AFTER = Duration.ofMinutes(2);
    /** New write-ups one visitor may start in an hour. */
    static final int NEW_PER_HOUR = 10;
    static final int REPORTS_TO_REWRITE = 3;
    /** Tries per write-up: a small model sometimes adds a number that isn't in the facts. */
    static final int ATTEMPTS = 2;
    static final Set<String> REPORT_REASONS = Set.of("WRONG", "MISLEADING", "OFFENSIVE", "OTHER");

    private final AdLookup ads;
    private final ComparisonStore store;
    private final ComparisonWriter writer;
    private final VisitorLimits limits;
    private final PriceInsights insights;
    private final SearchIndex index;
    private final Executor background;
    private final Clock clock;

    public ComparisonService(AdLookup ads, ComparisonStore store, ComparisonWriter writer, VisitorLimits limits,
                             PriceInsights insights, SearchIndex index, @Qualifier("comparisonExecutor") Executor background,
                             Clock clock) {
        this.ads = ads;
        this.store = store;
        this.writer = writer;
        this.limits = limits;
        this.insights = insights;
        this.index = index;
        this.background = background;
        this.clock = clock;
    }

    /** The two ads' facts, their differences, and where the write-up stands. */
    public CompareView compare(String leftSlug, String rightSlug) {
        Loaded loaded = load(leftSlug, rightSlug);
        WriteUpState writeUp = state(loaded, store.find(loaded.pair()));
        if (writeUp.status().equals("READY")) {
            store.viewed(loaded.pair());
        }
        AdDocument left = loaded.left().document();
        AdDocument right = loaded.right().document();
        List<Difference> differences = Differences.between(left, right);
        return new CompareView(facts(loaded.left()), facts(loaded.right()), differences, writeUp, alternatives(loaded));
    }

    /**
     * Starts the write-up when there isn't a current one (the browser asks once the facts are on
     * screen, then polls {@link #compare}). Returns where it stands.
     *
     * @param visitor who's asking (their address), for the hourly limit on new write-ups
     */
    public WriteUpState start(String leftSlug, String rightSlug, String visitor) {
        Loaded loaded = load(leftSlug, rightSlug);
        WriteUpState current = state(loaded, store.find(loaded.pair()));
        if (!Set.of("NONE", "STALE", "FAILED").contains(current.status())) {
            return current;
        }
        if (!limits.allow("compare", visitor, NEW_PER_HOUR)) {
            throw new RateLimitedException("TOO_MANY_COMPARISONS",
                    "You've asked for a lot of new comparisons. Try again in an hour; the facts are all here meanwhile.");
        }
        // To the microsecond, as Postgres keeps it: the finished job finds its claim by this time.
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        ComparedAd first = loaded.first();
        ComparedAd second = loaded.second();
        if (store.claim(loaded.pair(), first.sourceEventAt(), second.sourceEventAt(), PROMPT_VERSION, now,
                now.minus(STUCK_AFTER), now.minus(RETRY_FAILED_AFTER))) {
            background.execute(() -> write(loaded.pair(), now));
        }
        return state(loaded, store.find(loaded.pair()));
    }

    /** Someone thinks the write-up is wrong or misleading; enough reports and it's written again. */
    public boolean report(AuthenticatedUser reporter, String leftSlug, String rightSlug, String reason) {
        String why = reason == null ? "OTHER" : reason.strip().toUpperCase(Locale.ROOT);
        if (!REPORT_REASONS.contains(why)) {
            throw new BadRequestException("INVALID_REASON", "Say what's wrong: WRONG, MISLEADING, OFFENSIVE or OTHER");
        }
        Loaded loaded = load(leftSlug, rightSlug);
        return store.report(loaded.pair(), reporter.id(), why, clock.instant(), REPORTS_TO_REWRITE);
    }

    public List<PopularComparison> popular(int limit) {
        return store.popular(clock.instant(), Math.clamp(limit, 1, 24)).stream()
                .map(pair -> new PopularComparison(side(pair.first()), side(pair.second()), pair.views()))
                .toList();
    }

    // ── The write-up, in the background ─────────────────────────────────────────────────

    void write(Pair pair, Instant startedAt) {
        try {
            Optional<ComparedAd> first = ads.byId(pair.first());
            Optional<ComparedAd> second = ads.byId(pair.second());
            if (first.isEmpty() || second.isEmpty()) {
                store.failed(pair, startedAt, "An ad is missing from the read model");
                return;
            }
            String brief = brief(first.get(), second.get());
            WriteUpGrounding grounding = WriteUpGrounding.from(brief);
            List<Difference> differences = Differences.between(first.get().document(), second.get().document());
            Optional<WriteUp> written = Optional.empty();
            for (int attempt = 1; attempt <= ATTEMPTS && written.isEmpty(); attempt++) {
                written = attempt(pair, brief, grounding, differences);
            }
            String[] names = names(first.get().document(), second.get().document());
            written = written.map(writeUp -> writeUp.named(names[0], names[1]));
            Instant now = clock.instant();
            if (written.isPresent()) {
                store.ready(pair, startedAt, written.get(), writer.model(), now, now.plus(KEEP_FOR));
            } else {
                store.failed(pair, startedAt, "No write-up that keeps to the facts");
            }
        } catch (RuntimeException e) {
            log.warn("Comparison of {} and {} failed", pair.first(), pair.second(), e);
            store.failed(pair, startedAt, e.getClass().getSimpleName());
        }
    }

    /**
     * What the write-up calls the two vehicles in its sentences: year, make and model, and the
     * price as well when that's all the same ("2019 Ford Mustang at Rs 27,550,000").
     */
    static String[] names(AdDocument first, AdDocument second) {
        String one = first.manufactureYear() + " " + first.brandName() + " " + first.modelName();
        String other = second.manufactureYear() + " " + second.brandName() + " " + second.modelName();
        if (one.equals(other) && first.price() != null && second.price() != null) {
            return new String[] {one + " at " + money(first.price(), first.currency()), other + " at " + money(second.price(), second.currency())};
        }
        return new String[] {one, other};
    }

    /** One try: the model's answer, tidied and kept to the facts; why it was turned down goes to the log. */
    private Optional<WriteUp> attempt(Pair pair, String brief, WriteUpGrounding grounding, List<Difference> differences) {
        Optional<WriteUp> answer = writer.write(brief);
        if (answer.isEmpty()) {
            log.info("Comparison of {} and {}: no answer from the model", pair.first(), pair.second());
            return Optional.empty();
        }
        Optional<WriteUp> tidy = answer.get().cleaned();
        if (tidy.isEmpty()) {
            log.info("Comparison of {} and {}: the answer said nothing usable: {}", pair.first(), pair.second(), answer.get());
            return Optional.empty();
        }
        Optional<WriteUp> grounded = grounding.ground(tidy.get()).map(writeUp -> ClaimCheck.check(writeUp, differences))
                .flatMap(WriteUp::cleaned);
        if (grounded.isEmpty()) {
            log.info("Comparison of {} and {}: a number that isn't in the facts, or nothing right left: \"{}\" / \"{}\"",
                    pair.first(), pair.second(),
                    tidy.get().summary(), tidy.get().verdictReason());
        }
        return grounded;
    }

    /**
     * What the model is told: each vehicle's facts and MarketWave's price check, then the
     * differences. The write-up's numbers are checked against this text afterwards.
     */
    String brief(ComparedAd first, ComparedAd second) {
        List<Difference> differences = Differences.between(first.document(), second.document());
        StringBuilder text = new StringBuilder();
        describe(text, "FIRST", first, differences, Differences.Side.LEFT);
        describe(text, "SECOND", second, differences, Differences.Side.RIGHT);
        return text.toString();
    }

    private void describe(StringBuilder text, String label, ComparedAd ad, List<Difference> differences, Differences.Side side) {
        AdDocument d = ad.document();
        text.append(label).append(": ").append(d.manufactureYear()).append(' ').append(d.brandName()).append(' ').append(d.modelName());
        if (d.bodyTypeName() != null) {
            text.append(" (").append(d.bodyTypeName().toLowerCase(Locale.ROOT)).append(')');
        }
        text.append(", ad titled \"").append(d.title()).append("\"\n");
        line(text, "Price", d.price() == null ? null : money(d.price(), d.currency()) + (d.negotiable() ? ", negotiable" : ""));
        line(text, "Mileage", d.mileageKm() == null ? null : number(d.mileageKm()) + " km");
        line(text, "Condition", words(d.condition()));
        line(text, "Fuel", words(d.fuelType()));
        line(text, "Gearbox", words(d.transmission()));
        line(text, "Engine", d.engineCc() == null ? null : number(d.engineCc()) + " cc");
        line(text, "Colour", d.color());
        line(text, "First registered", d.registrationYear() == null ? null : String.valueOf(d.registrationYear()));
        line(text, "Features", d.features().isEmpty() ? null : String.join(", ", d.features().stream().map(ComparisonService::words).toList()));
        line(text, "Seller", d.storeId() != null ? "a dealer" : "a private seller");
        line(text, "Location", d.city());
        insight(d).ifPresent(insight -> line(text, "MarketWave price check", switch (insight.verdict()) {
            case BELOW -> -insight.differencePercent() + "% below similar ads";
            case ABOVE -> insight.differencePercent() + "% above similar ads";
            case FAIR -> "a fair price for similar ads";
        } + " (similar ads ask " + money(insight.estimate().low(), insight.estimate().currency()) + " to "
                + money(insight.estimate().high(), insight.estimate().currency()) + ")"));
        // Who wins each difference, said from this vehicle's side: small models get it wrong otherwise.
        line(text, "Better than the other", String.join("; ", differences.stream()
                .filter(difference -> difference.better() == side).map(difference -> versus(difference, true)).toList()));
        line(text, "Worse than the other", String.join("; ", differences.stream()
                .filter(difference -> difference.better() != null && difference.better() != side)
                .map(difference -> versus(difference, false)).toList()));
    }

    private static void line(StringBuilder text, String label, String value) {
        if (value != null && !value.isBlank()) {
            text.append("  ").append(label).append(": ").append(value).append('\n');
        }
    }

    /** A difference from one vehicle's side: "Rs 7,800,000 cheaper", or for the other "Rs 7,800,000 more expensive". */
    private static String versus(Difference difference, boolean better) {
        String by = difference.by() == null ? "" : difference.by().stripTrailingZeros().toPlainString();
        boolean one = "1".equals(by);
        return switch (difference.fact()) {
            case "price" -> money(difference.by(), difference.unit()) + (better ? " cheaper" : " more expensive");
            case "year" -> by + (one ? " year" : " years") + (better ? " newer" : " older");
            case "mileage" -> number(difference.by()) + (better ? " km fewer on the clock" : " km more on the clock");
            case "condition" -> better ? "better condition" : "worse condition";
            case "features" -> by + (better ? " more " : " fewer ") + (one ? "feature" : "features");
            default -> difference.fact();
        };
    }

    // ── Helpers ─────────────────────────────────────────────────────────────────────────

    /** The pair from the page's two slugs: both must exist and be the same kind of vehicle. */
    private Loaded load(String leftSlug, String rightSlug) {
        ComparedAd left = ads.bySlug(leftSlug).orElseThrow(() -> new NotFoundException("Ad", leftSlug));
        ComparedAd right = ads.bySlug(rightSlug).orElseThrow(() -> new NotFoundException("Ad", rightSlug));
        Pair pair = Pair.of(left.document().adId(), right.document().adId());
        String leftKind = left.document().categorySlug();
        if (leftKind == null || !leftKind.equals(right.document().categorySlug())) {
            throw new BusinessRuleException("DIFFERENT_TYPES", "Compare two vehicles of the same kind: a car with a car, a bike with a bike");
        }
        return new Loaded(pair, left, right);
    }

    private WriteUpState state(Loaded loaded, Optional<Stored> found) {
        Instant now = clock.instant();
        if (found.isPresent() && found.get().status() == Status.READY && fresh(found.get(), loaded, now)) {
            Stored stored = found.get();
            WriteUp content = loaded.pair().startsWith(loaded.left().document().adId()) ? stored.content() : stored.content().swapped();
            return new WriteUpState("READY", content, stored.model(), stored.writtenAt());
        }
        if (!loaded.left().live() || !loaded.right().live()) {
            return WriteUpState.of("NOT_FOR_SALE");
        }
        if (!writer.available()) {
            return WriteUpState.of("UNAVAILABLE");
        }
        if (found.isEmpty()) {
            return WriteUpState.of("NONE");
        }
        return switch (found.get().status()) {
            case GENERATING -> WriteUpState.of(found.get().startedAt().isBefore(now.minus(STUCK_AFTER)) ? "STALE" : "GENERATING");
            case FAILED -> WriteUpState.of("FAILED");
            case READY, STALE -> WriteUpState.of("STALE");
        };
    }

    private static boolean fresh(Stored stored, Loaded loaded, Instant now) {
        return stored.expiresAt() != null && stored.expiresAt().isAfter(now) && stored.promptVersion() >= PROMPT_VERSION
                && !loaded.first().sourceEventAt().isAfter(stored.firstEventAt())
                && !loaded.second().sourceEventAt().isAfter(stored.secondEventAt());
    }

    private AdFacts facts(ComparedAd ad) {
        return AdFacts.of(ad.document(), ad.live(), ad.live() ? insight(ad.document()).orElse(null) : null);
    }

    private Optional<AdPriceInsight> insight(AdDocument ad) {
        try {
            return insights.forAd(ad.adId());
        } catch (RuntimeException e) {
            // The price check is extra: a comparison shows without it.
            log.debug("No price insight for {}: {}", ad.adId(), e.toString());
            return Optional.empty();
        }
    }

    /** For a vehicle no longer for sale: live ones of the same model, else of the same kind. */
    private List<SearchHit> alternatives(Loaded loaded) {
        ComparedAd gone = !loaded.left().live() ? loaded.left() : !loaded.right().live() ? loaded.right() : null;
        if (gone == null) {
            return List.of();
        }
        AdDocument ad = gone.document();
        Set<UUID> shown = Set.of(loaded.left().document().adId(), loaded.right().document().adId());
        List<SearchHit> found = new ArrayList<>();
        for (SearchCriteria criteria : List.of(
                new SearchCriteria(null, ad.country(), ad.categorySlug(), ad.brandSlug(), ad.modelSlug(), null, null, null, null,
                        null, null, null, null, null, null, null, null, null, null),
                new SearchCriteria(null, ad.country(), ad.categorySlug(), null, null, null, null, null, null,
                        null, null, null, null, null, null, null, null, null, null))) {
            for (SearchHit hit : index.search(criteria, SortOrder.NEWEST, null, 8, false).items()) {
                if (!shown.contains(hit.id()) && found.stream().noneMatch(seen -> seen.id().equals(hit.id())) && found.size() < 4) {
                    found.add(hit);
                }
            }
            if (found.size() >= 2) {
                break;
            }
        }
        return found;
    }

    private static PopularSide side(ComparisonStore.PopularAd ad) {
        return new PopularSide(ad.slug(), ad.title(), ad.imageUrl(), ad.price(), ad.currency(), ad.year());
    }

    private static String money(BigDecimal amount, String currency) {
        String figure = number(amount);
        return "LKR".equals(currency) ? "Rs " + figure : (currency == null ? "" : currency + " ") + figure;
    }

    private static String number(Number value) {
        NumberFormat format = NumberFormat.getIntegerInstance(Locale.ENGLISH);
        return format.format(value);
    }

    /** HYBRID -> "hybrid", BRAND_NEW -> "brand new". */
    private static String words(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    /** The pair, and its ads as the page shows them; {@link #first()} and {@link #second()} are the pair's order. */
    private record Loaded(Pair pair, ComparedAd left, ComparedAd right) {
        ComparedAd first() {
            return pair.startsWith(left.document().adId()) ? left : right;
        }

        ComparedAd second() {
            return pair.startsWith(left.document().adId()) ? right : left;
        }
    }
}
