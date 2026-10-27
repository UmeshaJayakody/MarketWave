package com.marketwave.commons.core.text;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** URL slugs and dealer handles, e.g. "Toyota Prius 2018 - Hybrid" becomes "toyota-prius-2018-hybrid". */
public final class Slugs {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");
    private static final Pattern EDGE_DASHES = Pattern.compile("(^-+)|(-+$)");
    private static final Pattern HANDLE = Pattern.compile("^[a-z][a-z0-9-]{1,38}[a-z0-9]$");
    private static final int MAX_LENGTH = 80;

    /** Subdomains the platform itself uses; dealers cannot claim them. */
    public static final Set<String> RESERVED_HANDLES = Set.of(
            "www", "api", "app", "admin", "auth", "mail", "static", "cdn", "media", "assets",
            "help", "support", "blog", "status", "docs", "dev", "staging", "marketwave");

    private Slugs() {
    }

    public static String slugify(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String ascii = DIACRITICS.matcher(Normalizer.normalize(input, Normalizer.Form.NFD)).replaceAll("");
        String slug = NON_ALPHANUMERIC.matcher(ascii.toLowerCase(Locale.ROOT)).replaceAll("-");
        slug = EDGE_DASHES.matcher(slug).replaceAll("");
        if (slug.length() > MAX_LENGTH) {
            slug = EDGE_DASHES.matcher(slug.substring(0, MAX_LENGTH)).replaceAll("");
        }
        return slug;
    }

    /** Slug plus a short suffix from the ID, so titles can repeat without colliding. */
    public static String slugifyUnique(String input, UUID id) {
        String suffix = id.toString().replace("-", "").substring(26);
        String base = slugify(input);
        return base.isEmpty() ? suffix : base + "-" + suffix;
    }

    /** Subdomain-safe dealer handle: 3-40 chars, starts with a letter, letters/digits/single dashes. */
    public static boolean isValidHandle(String handle) {
        return handle != null
                && HANDLE.matcher(handle).matches()
                && !handle.contains("--")
                && !RESERVED_HANDLES.contains(handle);
    }
}
