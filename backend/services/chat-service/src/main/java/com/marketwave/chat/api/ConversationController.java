package com.marketwave.chat.api;

import com.marketwave.chat.application.ChatViews.ConversationSummary;
import com.marketwave.chat.application.ChatViews.ConversationView;
import com.marketwave.chat.application.ChatViews.MessageView;
import com.marketwave.chat.application.ChatViews.ReadState;
import com.marketwave.chat.application.ChatViews.UnreadSummary;
import com.marketwave.chat.application.ConversationService;
import com.marketwave.chat.domain.MessageText;
import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.commons.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Buyer-seller conversations. Messages are sent over HTTP (idempotent, rate limited at the
 * gateway, easy to retry); new messages, read receipts and typing arrive over the WebSocket.
 */
@RestController
@RequestMapping("/api/v1/chat")
@Tag(name = "Chat")
public class ConversationController {

    private final ConversationService conversations;

    public ConversationController(ConversationService conversations) {
        this.conversations = conversations;
    }

    /** About an ad ({@code adId}), a vehicle for rent ({@code rentalId}) or a trip bus ({@code tripBusId}): one of them. */
    public record StartRequest(UUID adId, UUID rentalId, UUID tripBusId,
                               @NotBlank @Size(max = MessageText.MAX_LENGTH) String body, @NotNull UUID clientMessageId) {
    }

    public record SendRequest(@NotBlank @Size(max = MessageText.MAX_LENGTH) String body, @NotNull UUID clientMessageId) {
    }

    public record ReadRequest(@PositiveOrZero Long upToSeq) {
    }

    public record StartResponse(ConversationView conversation, MessageView message) {
    }

    @PostMapping("/conversations")
    @Operation(summary = "Ask the seller about an ad (starts the conversation, or continues the one you have)")
    ResponseEntity<StartResponse> start(AuthenticatedUser user, @Valid @RequestBody StartRequest body) {
        long subjects = Stream.of(body.adId(), body.rentalId(), body.tripBusId()).filter(Objects::nonNull).count();
        if (subjects != 1) {
            throw new BadRequestException("SUBJECT_REQUIRED", "Send the ad, rental vehicle or trip bus the message is about");
        }
        ConversationService.Started started = body.adId() != null
                ? conversations.start(user, body.adId(), body.body(), body.clientMessageId())
                : body.rentalId() != null
                ? conversations.startAboutRental(user, body.rentalId(), body.body(), body.clientMessageId())
                : conversations.startAboutTripBus(user, body.tripBusId(), body.body(), body.clientMessageId());
        StartResponse response = new StartResponse(started.conversation(), started.message());
        return started.newConversation()
                ? ResponseEntity.created(URI.create("/api/v1/chat/conversations/" + started.conversation().id())).body(response)
                : ResponseEntity.ok(response);
    }

    @GetMapping("/conversations")
    CursorPage<ConversationSummary> inbox(AuthenticatedUser user, @RequestParam(required = false) String cursor,
                                          @RequestParam(defaultValue = "20") int limit) {
        return conversations.inbox(user, cursor, limit);
    }

    @GetMapping("/conversations/{conversationId}")
    ConversationView get(AuthenticatedUser user, @PathVariable UUID conversationId) {
        return conversations.get(user, conversationId);
    }

    /** 204 when there is none yet: an expected answer, not an error. */
    @GetMapping("/conversations/by-ad/{adId}")
    ResponseEntity<ConversationSummary> forAd(AuthenticatedUser user, @PathVariable UUID adId) {
        return conversations.forAd(user, adId).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/conversations/{conversationId}/messages")
    CursorPage<MessageView> messages(AuthenticatedUser user, @PathVariable UUID conversationId,
                                     @RequestParam(required = false) String before,
                                     @RequestParam(defaultValue = "30") int limit) {
        return conversations.messages(user, conversationId, before, limit);
    }

    @PostMapping("/conversations/{conversationId}/messages")
    @Operation(summary = "Send a message; resending the same clientMessageId returns the original (200)")
    ResponseEntity<MessageView> send(AuthenticatedUser user, @PathVariable UUID conversationId,
                                     @Valid @RequestBody SendRequest body) {
        ConversationService.Sent sent = conversations.send(user, conversationId, body.body(), body.clientMessageId());
        return ResponseEntity.status(sent.created() ? HttpStatus.CREATED : HttpStatus.OK).body(sent.message());
    }

    @PostMapping("/conversations/{conversationId}/read")
    ReadState read(AuthenticatedUser user, @PathVariable UUID conversationId,
                   @Valid @RequestBody(required = false) ReadRequest body) {
        return conversations.markRead(user, conversationId, body == null ? null : body.upToSeq());
    }

    @GetMapping("/unread")
    UnreadSummary unread(AuthenticatedUser user) {
        return conversations.unread(user);
    }
}
