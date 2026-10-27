package com.marketwave.notification.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.paging.Cursor;
import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.notification.domain.Category;
import com.marketwave.notification.domain.Notification;
import com.marketwave.notification.domain.NotificationRepository;
import com.marketwave.notification.domain.Preference;
import com.marketwave.notification.domain.PreferenceRepository;
import com.marketwave.notification.domain.Preferences;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** A person's notification feed and their channel choices. */
@Service
public class InboxService {

    public record NotificationView(UUID id, String category, String type, String title, String body, String link,
                                   String imageUrl, Instant createdAt, boolean read) {
    }

    public record UnreadCount(long count) {
    }

    public record PreferenceView(Category category, boolean inApp, boolean email, boolean inAppAdjustable,
                                 boolean emailAdjustable) {
    }

    public record PreferenceChange(Category category, boolean inApp, boolean email) {
    }

    private static final int MAX_PAGE = 50;

    private final NotificationRepository notifications;
    private final PreferenceRepository preferences;
    private final NotificationProperties properties;
    private final Clock clock;

    public InboxService(NotificationRepository notifications, PreferenceRepository preferences,
                        NotificationProperties properties, Clock clock) {
        this.notifications = notifications;
        this.preferences = preferences;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CursorPage<NotificationView> feed(AuthenticatedUser user, String cursor, int limit) {
        int size = Math.clamp(limit, 1, MAX_PAGE);
        List<Notification> rows;
        if (cursor == null || cursor.isBlank()) {
            rows = notifications.findByUserIdOrderByCreatedAtDescIdDesc(user.id(), Limit.of(size + 1));
        } else {
            Cursor after = Cursor.decode(cursor);
            rows = notifications.findPageAfter(user.id(), parseInstant(after.sortValue()), after.id(), Limit.of(size + 1));
        }
        return CursorPage.of(rows, size, n -> new Cursor(n.getCreatedAt().toString(), n.getId())).map(InboxService::view);
    }

    @Transactional(readOnly = true)
    public UnreadCount unreadCount(AuthenticatedUser user) {
        return new UnreadCount(notifications.countByUserIdAndReadAtIsNull(user.id()));
    }

    @Transactional
    public NotificationView markRead(AuthenticatedUser user, UUID notificationId) {
        Notification notification = notifications.findByIdAndUserId(notificationId, user.id())
                .orElseThrow(() -> new NotFoundException("Notification", notificationId));
        notification.markRead(clock.instant());
        return view(notification);
    }

    @Transactional
    public UnreadCount markAllRead(AuthenticatedUser user) {
        notifications.markAllRead(user.id(), clock.instant());
        return new UnreadCount(0);
    }

    @Transactional(readOnly = true)
    public List<PreferenceView> preferences(AuthenticatedUser user) {
        Preferences chosen = preferences.preferencesOf(user.id());
        return Arrays.stream(Category.values())
                .map(category -> new PreferenceView(category, chosen.inApp(category), chosen.email(category),
                        category.inAppAdjustable(), category.emailAdjustable()))
                .toList();
    }

    @Transactional
    public List<PreferenceView> updatePreferences(AuthenticatedUser user, List<PreferenceChange> changes) {
        Instant now = clock.instant();
        for (PreferenceChange change : changes) {
            Preference preference = preferences.findById(new Preference.Key(user.id(), change.category()))
                    .orElseGet(() -> new Preference(user.id(), change.category(), change.inApp(), change.email(), now));
            preference.change(change.inApp(), change.email(), now);
            preferences.save(preference);
        }
        return preferences(user);
    }

    /** Old notifications are deleted; the feed is a recent-activity list, not an archive. */
    @Transactional
    public int purgeOld() {
        return notifications.deleteCreatedBefore(clock.instant().minus(properties.retention()));
    }

    private static NotificationView view(Notification n) {
        return new NotificationView(n.getId(), n.getCategory().name(), n.getType(), n.getTitle(), n.getBody(),
                n.getLink(), n.getImageUrl(), n.getCreatedAt(), n.isRead());
    }

    private static Instant parseInstant(String value) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("INVALID_CURSOR", "The pagination cursor is malformed");
        }
    }
}
