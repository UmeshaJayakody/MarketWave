package com.marketwave.search.application.port;

import com.marketwave.search.domain.compare.Pair;
import com.marketwave.search.domain.compare.WriteUp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Write-ups of compared pairs. The row is also the lock: of many visitors opening a pair at once,
 * only the one whose {@link #claim} succeeds starts the model.
 */
public interface ComparisonStore {

    enum Status { GENERATING, READY, FAILED, STALE }

    /**
     * @param firstEventAt  the first ad's last event when this write-up was started
     * @param startedAt     when the current (or last) attempt started
     */
    record Stored(Pair pair, Status status, WriteUp content, String model, int promptVersion, Instant firstEventAt,
                  Instant secondEventAt, Instant startedAt, Instant writtenAt, Instant expiresAt) {
    }

    record PopularAd(String slug, String title, String imageUrl, BigDecimal price, String currency, int year) {
    }

    record Popular(PopularAd first, PopularAd second, int views) {
    }

    Optional<Stored> find(Pair pair);

    /**
     * Makes this caller the pair's writer, starting at {@code now}: when there's no row yet, or
     * the row failed (before {@code failedBefore}), was marked stale, is stuck generating (since
     * before {@code stuckBefore}), or is a written one that has expired, predates either ad's
     * last event or an older prompt. Returns false when someone else is writing it or it's
     * still good.
     */
    boolean claim(Pair pair, Instant firstEventAt, Instant secondEventAt, int promptVersion, Instant now,
                  Instant stuckBefore, Instant failedBefore);

    /** Stores the write-up, unless another attempt has claimed the pair since {@code startedAt}. */
    boolean ready(Pair pair, Instant startedAt, WriteUp content, String model, Instant now, Instant expiresAt);

    void failed(Pair pair, Instant startedAt, String error);

    void viewed(Pair pair);

    /**
     * Records one person's report of a written comparison; the {@code rewriteAt}-th marks it
     * stale (written again next time). False when they had already reported it or it isn't written.
     */
    boolean report(Pair pair, UUID reporterId, String reason, Instant now, int rewriteAt);

    /** The most viewed written comparisons whose ads are both still for sale. */
    List<Popular> popular(Instant now, int limit);
}
