package org.motionstack.marketwave.notificationservice.controller;

import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.notificationservice.dto.NotificationResponse;
import org.motionstack.marketwave.notificationservice.model.Notification;
import org.motionstack.marketwave.notificationservice.repository.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationRepository notificationRepo;

    @GetMapping
    public List<NotificationResponse> getAll(Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        return notificationRepo.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @GetMapping("/unread-count")
    public Map<String, Long> getUnreadCount(Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        long count = notificationRepo.countByUserIdAndIsRead(userId, false);
        return Map.of("count", count);
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markRead(@PathVariable UUID id, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        Notification n = notificationRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!n.getUserId().equals(userId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        n.setIsRead(true);
        return toResponse(notificationRepo.save(n));
    }

    @PostMapping("/mark-all-read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        notificationRepo.markAllReadByUserId(userId);
    }

    private NotificationResponse toResponse(Notification n) {
        NotificationResponse r = new NotificationResponse();
        r.setId(n.getId());
        r.setUserId(n.getUserId());
        r.setType(n.getType());
        r.setTitle(n.getTitle());
        r.setMessage(n.getMessage());
        r.setData(n.getData());
        r.setActionUrl(n.getActionUrl());
        r.setIsRead(n.getIsRead());
        r.setCreatedAt(n.getCreatedAt());
        return r;
    }
}
