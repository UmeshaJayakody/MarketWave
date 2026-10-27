package com.marketwave.notification.domain;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Everything one person chose, with each category's defaults for what they never changed. */
public final class Preferences {

    private final Map<Category, Preference> chosen = new EnumMap<>(Category.class);

    public Preferences(List<Preference> saved) {
        saved.forEach(preference -> chosen.put(preference.category(), preference));
    }

    public boolean inApp(Category category) {
        Preference preference = chosen.get(category);
        return preference == null ? category.inAppByDefault() : preference.inApp();
    }

    public boolean email(Category category) {
        Preference preference = chosen.get(category);
        return preference == null ? category.emailByDefault() : preference.email();
    }
}
