package com.marketwave.site.application;

import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.site.application.StoreViews.BlogPostSummary;
import com.marketwave.site.application.StoreViews.BlogPostView;
import com.marketwave.site.domain.BlogPost;
import com.marketwave.site.domain.BlogPostRepository;
import com.marketwave.site.domain.Store;
import com.marketwave.site.domain.StoreRepository;
import com.marketwave.site.domain.StoreRole.Permission;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
public class BlogService {

    private final BlogPostRepository posts;
    private final StoreRepository stores;
    private final StoreAccess access;
    private final ApplicationEventPublisher localEvents;
    private final Clock clock;

    public BlogService(BlogPostRepository posts, StoreRepository stores, StoreAccess access,
                       ApplicationEventPublisher localEvents, Clock clock) {
        this.posts = posts;
        this.stores = stores;
        this.access = access;
        this.localEvents = localEvents;
        this.clock = clock;
    }

    public record PostInput(String title, String excerpt, String body, String coverUrl) {
    }

    @Transactional(readOnly = true)
    public List<BlogPostView> list(AuthenticatedUser user, UUID storeId) {
        access.require(storeId, user.id(), Permission.WRITE_BLOG);
        return posts.findByStoreIdOrderByCreatedAtDesc(storeId).stream().map(BlogService::view).toList();
    }

    @Transactional
    public BlogPostView create(AuthenticatedUser user, UUID storeId, PostInput input) {
        access.require(storeId, user.id(), Permission.WRITE_BLOG);
        return view(posts.saveAndFlush(new BlogPost(storeId, user.id(), input.title(), input.excerpt(), input.body(),
                input.coverUrl())));
    }

    @Transactional
    public BlogPostView update(AuthenticatedUser user, UUID storeId, UUID postId, PostInput input) {
        StoreAccess.Granted granted = access.require(storeId, user.id(), Permission.WRITE_BLOG);
        BlogPost post = owned(storeId, postId);
        post.edit(input.title(), input.excerpt(), input.body(), input.coverUrl());
        changed(granted.store(), post);
        return view(posts.saveAndFlush(post));
    }

    @Transactional
    public BlogPostView publish(AuthenticatedUser user, UUID storeId, UUID postId, boolean published) {
        StoreAccess.Granted granted = access.require(storeId, user.id(), Permission.WRITE_BLOG);
        BlogPost post = owned(storeId, postId);
        if (published) {
            post.publish(clock.instant());
        } else {
            post.unpublish();
        }
        localEvents.publishEvent(new SiteChanged(granted.store().getHandle()));
        return view(posts.saveAndFlush(post));
    }

    @Transactional
    public void delete(AuthenticatedUser user, UUID storeId, UUID postId) {
        StoreAccess.Granted granted = access.require(storeId, user.id(), Permission.WRITE_BLOG);
        BlogPost post = owned(storeId, postId);
        changed(granted.store(), post);
        posts.delete(post);
    }

    @Transactional(readOnly = true)
    public List<BlogPostSummary> publishedPosts(String handle, int limit) {
        Store store = activeStore(handle);
        return posts.findByStoreIdAndStatusOrderByPublishedAtDesc(store.getId(), BlogPost.Status.PUBLISHED,
                        Limit.of(Math.clamp(limit, 1, 50))).stream()
                .map(post -> new BlogPostSummary(post.getSlug(), post.getTitle(), post.getExcerpt(), post.getCoverUrl(),
                        post.getPublishedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public BlogPostView publishedPost(String handle, String slug) {
        Store store = activeStore(handle);
        return posts.findByStoreIdAndSlugAndStatus(store.getId(), slug, BlogPost.Status.PUBLISHED).map(BlogService::view)
                .orElseThrow(() -> new NotFoundException("Post", slug));
    }

    private Store activeStore(String handle) {
        return stores.findByHandleIgnoringCase(handle).filter(Store::isActive).orElseThrow(() -> new NotFoundException("Site", handle));
    }

    private BlogPost owned(UUID storeId, UUID postId) {
        return posts.findById(postId).filter(post -> post.getStoreId().equals(storeId))
                .orElseThrow(() -> new NotFoundException("Post", postId));
    }

    /** Only published posts are on the site; changes to drafts need no refresh. */
    private void changed(Store store, BlogPost post) {
        if (post.getStatus() == BlogPost.Status.PUBLISHED) {
            localEvents.publishEvent(new SiteChanged(store.getHandle()));
        }
    }

    private static BlogPostView view(BlogPost post) {
        return new BlogPostView(post.getId(), post.getSlug(), post.getTitle(), post.getExcerpt(), post.getBody(),
                post.getCoverUrl(), post.getStatus().name(), post.getPublishedAt(), post.getUpdatedAt(), post.getVersion());
    }
}
