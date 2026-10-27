package com.marketwave.site.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BlogPostRepository extends JpaRepository<BlogPost, UUID> {

    List<BlogPost> findByStoreIdOrderByCreatedAtDesc(UUID storeId);

    List<BlogPost> findByStoreIdAndStatusOrderByPublishedAtDesc(UUID storeId, BlogPost.Status status, Limit limit);

    Optional<BlogPost> findByStoreIdAndSlugAndStatus(UUID storeId, String slug, BlogPost.Status status);
}
