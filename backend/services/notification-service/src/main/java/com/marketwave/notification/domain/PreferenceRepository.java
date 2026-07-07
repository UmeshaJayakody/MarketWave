package com.marketwave.notification.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PreferenceRepository extends JpaRepository<Preference, Preference.Key> {

    List<Preference> findByIdUserId(UUID userId);

    default Preferences preferencesOf(UUID userId) {
        return new Preferences(findByIdUserId(userId));
    }
}
