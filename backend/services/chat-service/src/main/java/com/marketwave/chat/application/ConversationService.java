package com.marketwave.chat.application;

import com.marketwave.chat.application.ChatViews.ConversationSummary;
import com.marketwave.chat.application.ChatViews.ConversationView;
import com.marketwave.chat.application.ChatViews.MessageView;
import com.marketwave.chat.application.ChatViews.ReadState;
import com.marketwave.chat.application.ChatViews.UnreadSummary;
import com.marketwave.chat.application.port.AdCatalog;
import com.marketwave.chat.application.port.AdCatalog.ChatableAd;
import com.marketwave.chat.application.port.Presence;
import com.marketwave.chat.application.port.RentalCatalog;
import com.marketwave.chat.application.port.RentalCatalog.ChatableRental;
import com.marketwave.chat.application.realtime.Delivery;
import com.marketwave.chat.application.realtime.RealtimeEvent;
import com.marketwave.chat.domain.Conversation;
import com.marketwave.chat.domain.ConversationRepository;
import com.marketwave.chat.domain.Message;
import com.marketwave.chat.domain.MessageRepository;
import com.marketwave.chat.domain.MessageText;
import com.marketwave.chat.domain.event.MessageSent;
import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.error.RateLimitedException;
import com.marketwave.commons.core.paging.Cursor;
import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Conversations and messages. Transactions are opened explicitly ({@link TransactionTemplate})
 * because {@link #start} has to call listing-service <em>before</em> any transaction: a
 * database connection is never held while waiting on another service.
 */
@Service
public class ConversationService {

    public record Started(ConversationView conversation, MessageView message, boolean newConversation) {
    }

    public record Sent(MessageView message, boolean created) {
    }

    private static final int MAX_PAGE = 50;
    private static final int NAME_LENGTH = 80;

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final AdCatalog ads;
    private final RentalCatalog rentals;
    private final Presence presence;
    private final DomainEventPublisher events;
    private final ApplicationEventPublisher localEvents;
    private final ChatProperties properties;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final TransactionTemplate readOnly;

    public ConversationService(ConversationRepository conversations, MessageRepository messages, AdCatalog ads,
                               RentalCatalog rentals, Presence presence, DomainEventPublisher events,
                               ApplicationEventPublisher localEvents, ChatProperties properties, Clock clock,
                               PlatformTransactionManager transactionManager) {
        this.conversations = conversations;
        this.messages = messages;
        this.ads = ads;
        this.rentals = rentals;
        this.presence = presence;
        this.events = events;
        this.localEvents = localEvents;
        this.properties = properties;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
    }

    /**
     * Asks a seller about an ad: opens the conversation with a first message, or adds the
     * message to the one this buyer already has about that ad.
     */
    public Started start(AuthenticatedUser buyer, UUID adId, String body, UUID clientMessageId) {
        MessageText.normalize(body);
        Optional<UUID> existing = readOnly.execute(status ->
                conversations.findBySubjectAndAdIdAndBuyerId(Conversation.Subject.AD, adId, buyer.id()).map(Conversation::getId));
        UUID conversationId = existing.orElseGet(() -> open(buyer, adId));
        Sent sent = send(buyer, conversationId, body, clientMessageId);
        return new Started(get(buyer, conversationId), sent.message(), existing.isEmpty());
    }

    private UUID open(AuthenticatedUser buyer, UUID adId) {
        if (!buyer.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address to message sellers");
        }
        ChatableAd ad = ads.find(adId).orElseThrow(() -> new NotFoundException("Ad", adId));
        if (!buyer.mayUseStore(ad.storeId())) {
            // A dealer website's customer writes to that dealer about its own vehicles only.
            throw new NotFoundException("Ad", adId);
        }
        if (!ad.isLive()) {
            throw new BusinessRuleException("AD_NOT_AVAILABLE", "This vehicle is no longer for sale");
        }
        Instant now = now();
        try {
            return tx.execute(status -> {
                long recent = conversations.countByBuyerIdAndCreatedAtAfter(buyer.id(), now.minus(Duration.ofDays(1)));
                if (recent >= properties.newConversationsPerDay()) {
                    throw new RateLimitedException("TOO_MANY_CONVERSATIONS",
                            "You have contacted a lot of sellers today. Try again tomorrow.");
                }
                Conversation conversation = new Conversation(
                        new Conversation.AdSnapshot(ad.id(), ad.title(), ad.slug(), ad.imageUrl(), ad.price(), ad.currency()),
                        buyer.id(), name(buyer.displayName(), "Buyer"), ad.ownerId(), name(ad.sellerName(), "Seller"),
                        ad.storeId(), buyer.site(), now);
                return conversations.saveAndFlush(conversation).getId();
            });
        } catch (DataIntegrityViolationException raced) {
            // The same buyer opened it a moment ago (double click, two tabs): continue that one.
            return readOnly.execute(status -> conversations.findBySubjectAndAdIdAndBuyerId(Conversation.Subject.AD, adId, buyer.id()))
                    .map(Conversation::getId)
                    .orElseThrow(() -> raced);
        }
    }

    /**
     * Asks the owner of a vehicle for rent about it: opens the conversation with a first message,
     * or adds the message to the one this person already has about that vehicle.
     */
    public Started startAboutRental(AuthenticatedUser renter, UUID vehicleId, String body, UUID clientMessageId) {
        return startAbout(Conversation.Subject.RENTAL, renter, vehicleId, body, clientMessageId);
    }

    /**
     * Asks a trip bus's operator about it (before asking it for a trip, or about one): one
     * conversation per traveller and bus, like a rental vehicle's.
     */
    public Started startAboutTripBus(AuthenticatedUser traveller, UUID busId, String body, UUID clientMessageId) {
        return startAbout(Conversation.Subject.TRIP, traveller, busId, body, clientMessageId);
    }

    private Started startAbout(Conversation.Subject subject, AuthenticatedUser renter, UUID vehicleId, String body,
                               UUID clientMessageId) {
        MessageText.normalize(body);
        Optional<UUID> existing = readOnly.execute(status -> conversations
                .findBySubjectAndAdIdAndBuyerId(subject, vehicleId, renter.id()).map(Conversation::getId));
        UUID conversationId = existing.orElseGet(() -> openAboutRental(subject, renter, vehicleId));
        Sent sent = send(renter, conversationId, body, clientMessageId);
        return new Started(get(renter, conversationId), sent.message(), existing.isEmpty());
    }

    private UUID openAboutRental(Conversation.Subject subject, AuthenticatedUser renter, UUID vehicleId) {
        boolean bus = subject == Conversation.Subject.TRIP;
        String thing = bus ? "Bus" : "Vehicle";
        if (!renter.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address to message owners");
        }
        if (renter.site() != null) {
            // Rentals and trips are MarketWave's: a dealer website's customer account doesn't reach them.
            throw new NotFoundException(thing, vehicleId);
        }
        ChatableRental vehicle = (bus ? rentals.findTripBus(vehicleId) : rentals.find(vehicleId))
                .orElseThrow(() -> new NotFoundException(thing, vehicleId));
        if (!vehicle.available()) {
            throw bus ? new BusinessRuleException("BUS_NOT_AVAILABLE", "This bus isn't taking trips at the moment")
                    : new BusinessRuleException("RENTAL_NOT_AVAILABLE", "This vehicle isn't for rent at the moment");
        }
        Instant now = now();
        try {
            return tx.execute(status -> {
                long recent = conversations.countByBuyerIdAndCreatedAtAfter(renter.id(), now.minus(Duration.ofDays(1)));
                if (recent >= properties.newConversationsPerDay()) {
                    throw new RateLimitedException("TOO_MANY_CONVERSATIONS",
                            "You have contacted a lot of people today. Try again tomorrow.");
                }
                Conversation conversation = Conversation.aboutRental(subject,
                        new Conversation.AdSnapshot(vehicle.id(), vehicle.title(), vehicle.slug(), vehicle.imageUrl(),
                                vehicle.dailyRate(), "LKR"),
                        renter.id(), name(renter.displayName(), bus ? "Traveller" : "Renter"), vehicle.ownerId(),
                        name(vehicle.ownerName(), bus ? "Operator" : "Owner"), now);
                return conversations.saveAndFlush(conversation).getId();
            });
        } catch (DataIntegrityViolationException raced) {
            return readOnly.execute(status -> conversations.findBySubjectAndAdIdAndBuyerId(subject, vehicleId, renter.id()))
                    .map(Conversation::getId)
                    .orElseThrow(() -> raced);
        }
    }

    /**
     * Sends a message. Retrying with the same {@code clientMessageId} (say, after a timeout)
     * returns the original message instead of posting it twice.
     */
    public Sent send(AuthenticatedUser sender, UUID conversationId, String body, UUID clientMessageId) {
        String text = MessageText.normalize(body);
        return tx.execute(status -> {
            Conversation conversation = lockAsParticipant(conversationId, sender.id());
            Optional<Message> earlier = messages.findBySenderIdAndClientMessageId(sender.id(), clientMessageId);
            if (earlier.isPresent()) {
                if (!earlier.get().getConversationId().equals(conversationId)) {
                    throw new ConflictException("CLIENT_MESSAGE_ID_REUSED", "This message ID was already used in another conversation");
                }
                return new Sent(ChatViews.message(earlier.get()), false);
            }

            Message message = messages.save(conversation.append(sender.id(), clientMessageId, text, now()));
            UUID recipient = conversation.otherParty(sender.id());
            MessageView view = ChatViews.message(message);
            events.publish(Topics.CHAT_EVENTS, new MessageSent(conversation.getId(), message.getId(), message.getSeq(),
                    conversation.getAdId(), conversation.getAdTitle(), conversation.getAdSlug(), sender.id(),
                    conversation.otherPartyName(recipient), recipient, conversation.getLastMessagePreview(),
                    presence.isConnected(recipient), message.getSentAt()));
            localEvents.publishEvent(new Delivery.Batch(List.of(
                    new Delivery(recipient, new RealtimeEvent.NewMessage(conversation.getId(), view,
                            conversation.unreadFor(recipient), conversation.readSeqOf(sender.id()))),
                    new Delivery(sender.id(), new RealtimeEvent.NewMessage(conversation.getId(), view,
                            conversation.unreadFor(sender.id()), conversation.readSeqOf(recipient))))));
            return new Sent(view, true);
        });
    }

    /** The viewer's inbox, most recent activity first. */
    public CursorPage<ConversationSummary> inbox(AuthenticatedUser user, String cursor, int limit) {
        int size = pageSize(limit);
        Specification<Conversation> spec = (root, query, cb) ->
                cb.or(cb.equal(root.get("buyerId"), user.id()), cb.equal(root.get("sellerId"), user.id()));
        if (cursor != null && !cursor.isBlank()) {
            Cursor after = Cursor.decode(cursor);
            Instant at = parseInstant(after.sortValue());
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.lessThan(root.get("lastMessageAt"), at),
                    cb.and(cb.equal(root.get("lastMessageAt"), at), cb.lessThan(root.<UUID>get("id"), after.id()))));
        }
        Specification<Conversation> where = spec;
        List<Conversation> rows = readOnly.execute(status -> conversations.findAll(where,
                PageRequest.of(0, size + 1, Sort.by(Sort.Direction.DESC, "lastMessageAt", "id"))).getContent());
        return CursorPage.of(rows, size, c -> new Cursor(c.getLastMessageAt().toString(), c.getId()))
                .map(c -> ChatViews.summary(c, user.id()));
    }

    public ConversationView get(AuthenticatedUser user, UUID conversationId) {
        Conversation conversation = readOnly.execute(status -> asParticipant(conversationId, user.id()));
        return ChatViews.view(conversation, user.id(), presence.isConnected(conversation.otherParty(user.id())));
    }

    /** The buyer's existing conversation about an ad, so the ad page can offer to continue it. */
    public Optional<ConversationSummary> forAd(AuthenticatedUser buyer, UUID adId) {
        return readOnly.execute(status -> conversations.findBySubjectAndAdIdAndBuyerId(Conversation.Subject.AD, adId, buyer.id())
                .map(c -> ChatViews.summary(c, buyer.id())));
    }

    /** Newest first; {@code before} is the {@code nextCursor} of the previous page. */
    public CursorPage<MessageView> messages(AuthenticatedUser user, UUID conversationId, String before, int limit) {
        int size = pageSize(limit);
        long beforeSeq = parseSeq(before);
        return readOnly.execute(status -> {
            asParticipant(conversationId, user.id());
            List<Message> rows = messages.findByConversationIdAndSeqLessThanOrderBySeqDesc(
                    conversationId, beforeSeq, Limit.of(size + 1));
            boolean more = rows.size() > size;
            List<Message> page = more ? rows.subList(0, size) : rows;
            return new CursorPage<>(page.stream().map(ChatViews::message).toList(),
                    more ? String.valueOf(page.getLast().getSeq()) : null);
        });
    }

    /**
     * The reader has seen everything up to {@code upToSeq} (the latest message when null). The
     * other side is told, so their messages show as seen.
     */
    public ReadState markRead(AuthenticatedUser reader, UUID conversationId, Long upToSeq) {
        return tx.execute(status -> {
            Conversation conversation = lockAsParticipant(conversationId, reader.id());
            long target = upToSeq == null ? conversation.getLastSeq() : Math.min(upToSeq, conversation.getLastSeq());
            if (target > conversation.readSeqOf(reader.id())) {
                int unread = (int) messages.countFromOthersAfter(conversationId, reader.id(), target);
                conversation.markRead(reader.id(), target, unread);
                RealtimeEvent read = new RealtimeEvent.MessagesRead(conversationId, reader.id(),
                        conversation.readSeqOf(reader.id()), conversation.unreadFor(reader.id()));
                localEvents.publishEvent(new Delivery.Batch(List.of(
                        new Delivery(conversation.otherParty(reader.id()), read), new Delivery(reader.id(), read))));
            }
            return new ReadState(conversationId, conversation.readSeqOf(reader.id()), conversation.unreadFor(reader.id()));
        });
    }

    public UnreadSummary unread(AuthenticatedUser user) {
        return new UnreadSummary(readOnly.execute(status -> conversations.countWithUnread(user.id())));
    }

    /** Relays "is typing" to the other side. Not stored; ignored for anyone outside the conversation. */
    public void typing(UUID userId, UUID conversationId) {
        readOnly.execute(status -> conversations.findById(conversationId).filter(c -> c.hasParticipant(userId)))
                .ifPresent(c -> localEvents.publishEvent(new Delivery.Batch(List.of(new Delivery(c.otherParty(userId),
                        new RealtimeEvent.Typing(conversationId, userId))))));
    }

    /** Keeps names in conversations current when someone changes theirs (identity events). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void participantRenamed(UUID userId, String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return;
        }
        conversations.findAllWithParticipant(userId).forEach(c -> c.renameParticipant(userId, name(displayName, "")));
    }

    private Conversation asParticipant(UUID conversationId, UUID userId) {
        return conversations.findById(conversationId)
                .filter(c -> c.hasParticipant(userId))
                .orElseThrow(() -> new NotFoundException("Conversation", conversationId));
    }

    private Conversation lockAsParticipant(UUID conversationId, UUID userId) {
        // Outsiders get the same 404 as for a conversation that does not exist.
        return conversations.findByIdForUpdate(conversationId)
                .filter(c -> c.hasParticipant(userId))
                .orElseThrow(() -> new NotFoundException("Conversation", conversationId));
    }

    private Instant now() {
        // Postgres keeps microseconds; trimming here keeps cursors equal to what is stored.
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static String name(String displayName, String fallback) {
        String name = displayName == null || displayName.isBlank() ? fallback : displayName.strip();
        return name.length() <= NAME_LENGTH ? name : name.substring(0, NAME_LENGTH);
    }

    private static int pageSize(int limit) {
        return Math.clamp(limit, 1, MAX_PAGE);
    }

    private static long parseSeq(String before) {
        if (before == null || before.isBlank()) {
            return Long.MAX_VALUE;
        }
        try {
            return Long.parseLong(before);
        } catch (NumberFormatException e) {
            throw new BadRequestException("INVALID_CURSOR", "The pagination cursor is malformed");
        }
    }

    private static Instant parseInstant(String value) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("INVALID_CURSOR", "The pagination cursor is malformed");
        }
    }
}
