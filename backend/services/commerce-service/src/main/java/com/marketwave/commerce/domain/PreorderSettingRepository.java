package com.marketwave.commerce.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PreorderSettingRepository extends JpaRepository<PreorderSetting, UUID> {
}
