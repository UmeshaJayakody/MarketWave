package com.marketwave.identity.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.paging.Cursor;
import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.identity.domain.Role;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import com.marketwave.identity.domain.UserStatus;
import com.marketwave.identity.domain.event.UserReactivated;
import com.marketwave.identity.domain.event.UserRolesChanged;
import com.marketwave.identity.domain.event.UserSuspended;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Moderator and admin operations on accounts. */
@Service
public class AdminUserService {

    public record UserSearch(String query, UserStatus status, Role role) {
    }

    private final UserRepository users;
    private final SessionService sessions;
    private final DomainEventPublisher events;

    public AdminUserService(UserRepository users, SessionService sessions, DomainEventPublisher events) {
        this.users = users;
        this.sessions = sessions;
        this.events = events;
    }

    /**
     * Newest first with keyset pagination: UUIDv7 IDs sort by creation time, so
     * {@code id < :cursor ORDER BY id DESC} pages through users without OFFSET.
     */
    @Transactional(readOnly = true)
    public CursorPage<UserView> search(UserSearch search, String cursor, int limit) {
        Specification<User> spec = UserSpecifications.matching(search);
        if (cursor != null && !cursor.isBlank()) {
            spec = spec.and(UserSpecifications.idBefore(Cursor.decode(cursor).id()));
        }
        List<User> rows = users.findAll(spec, PageRequest.of(0, limit + 1, Sort.by(Sort.Direction.DESC, "id")))
                .getContent();
        return CursorPage.of(rows, limit, user -> new Cursor(user.getId().toString(), user.getId()))
                .map(UserView::of);
    }

    @Transactional(readOnly = true)
    public UserView get(UUID userId) {
        return UserView.of(load(userId));
    }

    /** Blocks sign-in and ends every session; other services hide the user's content on the event. */
    @Transactional
    public UserView suspend(UUID actorId, UUID userId, String reason) {
        if (actorId.equals(userId)) {
            throw new BusinessRuleException("CANNOT_SUSPEND_SELF", "You cannot suspend your own account");
        }
        User user = load(userId);
        if (user.hasRole(Role.ADMIN)) {
            throw new BusinessRuleException("CANNOT_SUSPEND_ADMIN", "Remove the admin role before suspending");
        }
        user.suspend();
        sessions.endAllSessions(userId);
        events.publish(Topics.IDENTITY_EVENTS, new UserSuspended(userId, reason, actorId));
        return UserView.of(user);
    }

    @Transactional
    public UserView reactivate(UUID actorId, UUID userId) {
        User user = load(userId);
        user.reactivate();
        events.publish(Topics.IDENTITY_EVENTS, new UserReactivated(userId, actorId));
        return UserView.of(user);
    }

    @Transactional
    public UserView replaceRoles(UUID actorId, UUID userId, Set<Role> roles) {
        if (actorId.equals(userId) && !roles.contains(Role.ADMIN)) {
            throw new BusinessRuleException("CANNOT_DEMOTE_SELF", "You cannot remove your own admin role");
        }
        User user = load(userId);
        user.replaceRoles(roles);
        events.publish(Topics.IDENTITY_EVENTS, new UserRolesChanged(userId, UserView.roleNames(user)));
        return UserView.of(user);
    }

    private User load(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("User", userId));
    }

    /** JPA Criteria built from optional filters; each filter is skipped when absent. */
    static final class UserSpecifications {

        private UserSpecifications() {
        }

        /** MarketWave's accounts: a dealer website's customers belong to that dealer. */
        static Specification<User> matching(UserSearch search) {
            return Specification.<User>where((root, cq, cb) -> cb.isNull(root.get("siteId")))
                    .and(text(search.query()))
                    .and(status(search.status()))
                    .and(role(search.role()));
        }

        static Specification<User> idBefore(UUID id) {
            return (root, query, cb) -> cb.lessThan(root.<UUID>get("id"), id);
        }

        private static Specification<User> text(String query) {
            if (query == null || query.isBlank()) {
                return Specification.unrestricted();
            }
            String pattern = "%" + query.trim().toLowerCase(Locale.ROOT).replace("%", "\\%") + "%";
            return (root, cq, cb) -> cb.or(
                    cb.like(root.<String>get("email"), pattern),
                    cb.like(cb.lower(root.<String>get("firstName")), pattern),
                    cb.like(cb.lower(root.<String>get("lastName")), pattern));
        }

        private static Specification<User> status(UserStatus status) {
            return status == null ? Specification.unrestricted() : (root, cq, cb) -> cb.equal(root.get("status"), status);
        }

        private static Specification<User> role(Role role) {
            return role == null ? Specification.unrestricted() : (root, cq, cb) -> cb.isMember(role, root.<Set<Role>>get("roles"));
        }
    }
}
