package com.marketwave.assistant.api;

import com.marketwave.assistant.application.AssistantService;
import com.marketwave.assistant.application.AssistantViews.ConversationSummary;
import com.marketwave.assistant.application.AssistantViews.ConversationView;
import com.marketwave.assistant.application.AssistantViews.StatusView;
import com.marketwave.assistant.application.ReplyEvent;
import com.marketwave.assistant.domain.Asker;
import com.marketwave.commons.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Ask MarketWave. Anyone may ask (the answer streams as server-sent events); a signed-in
 * visitor's chats are kept and listed. An anonymous visitor's browser sends the id it keeps
 * ({@value #VISITOR_HEADER}), which owns their chat for the day.
 */
@RestController
@RequestMapping("/api/v1/assistant")
@Tag(name = "Assistant", description = "Ask MarketWave: answers from the marketplace's data, help and guides")
public class AssistantController {

    public static final String VISITOR_HEADER = "X-Assistant-Visitor";

    private final AssistantService assistant;

    public AssistantController(AssistantService assistant) {
        this.assistant = assistant;
    }

    /** {@code conversationId}: to continue a chat; without it a new one starts. */
    public record AskRequest(@NotBlank @Size(max = 4000) String question, UUID conversationId) {
    }

    @PostMapping("/messages")
    @Operation(summary = "Ask a question; the answer streams back as server-sent events",
            description = "Events, in order: conversation {id, title}; then text {text} and card {kind, ...} as the answer is "
                          + "written; then done {messageId, offline, remainingToday} or error {message}. Refusals (too many "
                          + "questions today: 429; empty or too long: 400; not your chat: 404) are ordinary problem responses.")
    Flux<ServerSentEvent<Object>> ask(Optional<AuthenticatedUser> user, @Valid @RequestBody AskRequest body,
                                      HttpServletRequest request) {
        return assistant.ask(asker(user, request), body.conversationId(), body.question())
                .map(AssistantController::event);
    }

    @GetMapping("/status")
    @Operation(summary = "Whether the model is answering, and how many questions the visitor has left today")
    StatusView status(Optional<AuthenticatedUser> user, HttpServletRequest request) {
        return assistant.status(asker(user, request));
    }

    @GetMapping("/conversations")
    @Operation(summary = "My chats, latest first (kept 90 days after their last message)")
    List<ConversationSummary> history(AuthenticatedUser user, HttpServletRequest request) {
        return assistant.history(asker(Optional.of(user), request));
    }

    @GetMapping("/conversations/{id}")
    @Operation(summary = "One of my chats, with every message and what the assistant found")
    ConversationView conversation(AuthenticatedUser user, @PathVariable UUID id, HttpServletRequest request) {
        return assistant.conversation(asker(Optional.of(user), request), id);
    }

    @DeleteMapping("/conversations/{id}")
    @Operation(summary = "Delete one of my chats")
    ResponseEntity<Void> delete(AuthenticatedUser user, @PathVariable UUID id, HttpServletRequest request) {
        assistant.delete(asker(Optional.of(user), request), id);
        return ResponseEntity.noContent().build();
    }

    static ServerSentEvent<Object> event(ReplyEvent event) {
        return switch (event) {
            case ReplyEvent.Started started -> sse("conversation", Map.of("id", started.conversationId(), "title", started.title()));
            case ReplyEvent.Text text -> sse("text", Map.of("text", text.text()));
            case ReplyEvent.Found found -> sse("card", found.card());
            case ReplyEvent.Done done -> sse("done", done);
            case ReplyEvent.Failed failed -> sse("error", Map.of("message", failed.message()));
        };
    }

    private static ServerSentEvent<Object> sse(String name, Object data) {
        return ServerSentEvent.builder(data).event(name).build();
    }

    /** The address is the visitor's own, as the gateway worked it out (commons-web). */
    private static Asker asker(Optional<AuthenticatedUser> user, HttpServletRequest request) {
        String address = request.getRemoteAddr();
        if (user.isPresent()) {
            return Asker.signedIn(user.get().id(), user.get().displayName(), bearerToken(request), address);
        }
        return Asker.anonymous(visitorKey(request.getHeader(VISITOR_HEADER), address), address);
    }

    private static String bearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        return header != null && header.regionMatches(true, 0, "Bearer ", 0, 7) ? header.substring(7).strip() : null;
    }

    /** Never the browser's id itself: a hash of it (or, without one, of the address). */
    public static String visitorKey(String visitorId, String address) {
        String seed;
        try {
            seed = "visitor:" + UUID.fromString(visitorId == null ? "" : visitorId.strip());
        } catch (IllegalArgumentException e) {
            seed = "address:" + address;
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(seed.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
