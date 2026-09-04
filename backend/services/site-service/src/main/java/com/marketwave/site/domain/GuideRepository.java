package com.marketwave.site.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GuideRepository extends JpaRepository<Guide, UUID> {

    Page<Guide> findByStatusOrderByPublishedAtDesc(Guide.Status status, Pageable page);

    Page<Guide> findByStatusAndCategoryOrderByPublishedAtDesc(Guide.Status status, Guide.Category category, Pageable page);

    Optional<Guide> findBySlugAndStatus(String slug, Guide.Status status);

    List<Guide> findAllByOrderByUpdatedAtDesc();

    boolean existsBySlug(String slug);
}
