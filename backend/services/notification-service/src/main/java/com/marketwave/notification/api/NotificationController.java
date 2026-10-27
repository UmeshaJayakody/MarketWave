package com.marketwave.notification.api;

import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.notification.application.InboxService;
import com.marketwave.notification.application.InboxService.NotificationView;
import com.marketwave.notification.application.InboxService.PreferenceChange;
import com.marketwave.notification.application.InboxService.PreferenceView;
import com.marketwave.notification.application.InboxService.UnreadCount;
import com.marketwave.notification.domain.Category;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** The signed-in person's notifications and how they want to get them. */
@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications")
public class NotificationController {

    private final InboxService inbox;

    public NotificationController(InboxService inbox) {
        this.inbox = inbox;
    }

    public record PreferenceRequest(@NotNull Category category, boolean inApp, boolean email) {
    }

    @GetMapping
    CursorPage<NotificationView> feed(AuthenticatedUser user, @RequestParam(required = false) String cursor,
                                      @RequestParam(defaultValue = "20") int limit) {
        return inbox.feed(user, cursor, limit);
    }

    @GetMapping("/unread-count")
    UnreadCount unreadCount(AuthenticatedUser user) {
        return inbox.unreadCount(user);
    }

    @PostMapping("/{notificationId}/read")
    NotificationView read(AuthenticatedUser user, @PathVariable UUID notificationId) {
        return inbox.markRead(user, notificationId);
    }

    @PostMapping("/read-all")
    UnreadCount readAll(AuthenticatedUser user) {
        return inbox.markAllRead(user);
    }

    @GetMapping("/preferences")
    List<PreferenceView> preferences(AuthenticatedUser user) {
        return inbox.preferences(user);
    }

    @PutMapping("/preferences")
    List<PreferenceView> updatePreferences(AuthenticatedUser user,
                                           @Valid @RequestBody @Size(max = 10) List<@Valid PreferenceRequest> body) {
        return inbox.updatePreferences(user, body.stream()
                .map(change -> new PreferenceChange(change.category(), change.inApp(), change.email()))
                .toList());
    }
}
