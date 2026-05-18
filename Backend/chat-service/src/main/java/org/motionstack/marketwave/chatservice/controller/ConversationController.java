package org.motionstack.marketwave.chatservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.chatservice.dto.*;
import org.motionstack.marketwave.chatservice.model.Conversation;
import org.motionstack.marketwave.chatservice.model.Message;
import org.motionstack.marketwave.chatservice.repository.ConversationRepository;
import org.motionstack.marketwave.chatservice.repository.MessageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class ConversationController {

    private final ConversationRepository convRepo;
    private final MessageRepository msgRepo;

    @GetMapping("/api/me/conversations")
    public List<ConversationResponse> myConversations(Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        return convRepo.findByParticipant(userId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @PostMapping("/api/chat/conversations")
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationResponse createConversation(@Valid @RequestBody ConversationCreateRequest req, Authentication auth) {
        UUID buyerId = UUID.fromString(auth.getName());
        var existing = convRepo.findByBuyerIdAndSellerIdAndAdId(buyerId, req.getSellerId(), req.getAdId());
        if (existing.isPresent()) return toResponse(existing.get());

        Conversation conv = new Conversation();
        conv.setBuyerId(buyerId);
        conv.setSellerId(req.getSellerId());
        conv.setAdId(req.getAdId());
        conv.setOrderRequestId(req.getOrderRequestId());
        return toResponse(convRepo.save(conv));
    }

    @GetMapping("/api/chat/conversations/{id}/messages")
    public List<MessageResponse> getMessages(@PathVariable UUID id, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        Conversation conv = convRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!conv.getBuyerId().equals(userId) && !conv.getSellerId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return msgRepo.findByConversationIdOrderByCreatedAtAsc(id).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @PostMapping("/api/chat/conversations/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse sendMessage(@PathVariable UUID id,
                                        @Valid @RequestBody MessageCreateRequest req,
                                        Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        Conversation conv = convRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!conv.getBuyerId().equals(userId) && !conv.getSellerId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        Message msg = new Message();
        msg.setConversationId(id);
        msg.setSenderId(userId);
        msg.setContent(req.getContent());
        msg.setMessageType(req.getMessageType() != null ? req.getMessageType() : "TEXT");
        msg.setAttachmentUrl(req.getAttachmentUrl());
        msg = msgRepo.save(msg);

        // update conversation last_message
        conv.setLastMessage(req.getContent());
        conv.setLastMessageAt(Instant.now());
        if (userId.equals(conv.getBuyerId())) {
            conv.setSellerUnread(conv.getSellerUnread() + 1);
        } else {
            conv.setBuyerUnread(conv.getBuyerUnread() + 1);
        }
        convRepo.save(conv);

        return toResponse(msg);
    }

    @PostMapping("/api/chat/conversations/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable UUID id, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        Conversation conv = convRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (userId.equals(conv.getBuyerId())) {
            conv.setBuyerUnread(0);
        } else if (userId.equals(conv.getSellerId())) {
            conv.setSellerUnread(0);
        }
        convRepo.save(conv);
    }

    private ConversationResponse toResponse(Conversation c) {
        ConversationResponse r = new ConversationResponse();
        r.setId(c.getId());
        r.setAdId(c.getAdId());
        r.setOrderRequestId(c.getOrderRequestId());
        r.setBuyerId(c.getBuyerId());
        r.setSellerId(c.getSellerId());
        r.setLastMessage(c.getLastMessage());
        r.setLastMessageAt(c.getLastMessageAt());
        r.setBuyerUnread(c.getBuyerUnread());
        r.setSellerUnread(c.getSellerUnread());
        r.setCreatedAt(c.getCreatedAt());
        return r;
    }

    private MessageResponse toResponse(Message m) {
        MessageResponse r = new MessageResponse();
        r.setId(m.getId());
        r.setConversationId(m.getConversationId());
        r.setSenderId(m.getSenderId());
        r.setContent(m.getContent());
        r.setMessageType(m.getMessageType());
        r.setAttachmentUrl(m.getAttachmentUrl());
        r.setIsRead(m.getIsRead());
        r.setCreatedAt(m.getCreatedAt());
        return r;
    }
}
