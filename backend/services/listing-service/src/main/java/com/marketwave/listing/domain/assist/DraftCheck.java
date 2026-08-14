package com.marketwave.listing.domain.assist;

import com.marketwave.listing.domain.moderation.Checks;
import com.marketwave.listing.domain.moderation.ContactDetails;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whether a language model's draft may be shown to the seller: the right length, about this
 * vehicle, nothing our own moderation would refuse, and no numbers the seller never gave (a
 * mileage, an engine size or a year it made up). Anything else falls back to the template.
 */
public final class DraftCheck {

    public static final int MIN_LENGTH = 60;
    public static final int MAX_LENGTH = 1500;
    private static final Pattern NUMBER = Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?");

    private DraftCheck() {
    }

    public static boolean acceptable(String draft, VehicleFacts facts) {
        if (draft == null) {
            return false;
        }
        String text = draft.strip();
        if (text.length() < MIN_LENGTH || text.length() > MAX_LENGTH) {
            return false;
        }
        if (ContactDetails.present(text) || Checks.ProhibitedContent.blockedPhrase(text).isPresent()) {
            return false;
        }
        if (!text.toLowerCase(Locale.ROOT).contains(facts.model().toLowerCase(Locale.ROOT))) {
            return false;
        }
        Set<Long> known = new HashSet<>();
        known.add((long) facts.year());
        if (facts.mileageKm() != null) {
            known.add((long) facts.mileageKm());
            known.add(Math.round(facts.mileageKm() / 1000.0));
        }
        if (facts.engineCc() != null) {
            known.add((long) facts.engineCc());
        }
        Matcher number = NUMBER.matcher(text);
        while (number.find()) {
            String digits = number.group().replace(",", "");
            if (digits.contains(".") || digits.length() <= 1) {
                continue;     // "1.5L", "7 seats": too small to be a made-up mileage or year
            }
            if (!known.contains(Long.parseLong(digits))) {
                return false;
            }
        }
        return true;
    }
}
