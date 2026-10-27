package com.marketwave.site.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SiteVersionRepository extends JpaRepository<SiteVersion, UUID> {

    List<SiteVersion> findBySiteIdOrderByNumberDesc(UUID siteId, Limit limit);

    Optional<SiteVersion> findFirstBySiteIdOrderByNumberDesc(UUID siteId);

    Optional<SiteVersion> findByIdAndSiteId(UUID id, UUID siteId);
}
