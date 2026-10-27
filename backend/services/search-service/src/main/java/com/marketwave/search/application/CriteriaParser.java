package com.marketwave.search.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.search.application.port.CityGazetteer;
import com.marketwave.search.domain.GeoPoint;
import com.marketwave.search.domain.SearchCriteria;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Reads search criteria from the same query parameters the /vehicles page has in its URL
 * ({@code ?brand=toyota&fuel=plugin-hybrid&near=kandy&radiusKm=25}), so the frontend passes
 * its URL straight through and a saved search is just a saved query string.
 */
@Component
public class CriteriaParser {

    /** The filter parameters, in the order they appear in canonical query strings. */
    public static final List<String> FILTER_KEYS = List.of(
            "q", "country", "category", "brand", "model", "body", "fuel", "transmission", "condition",
            "yearMin", "yearMax", "priceMin", "priceMax", "mileageMax", "city", "near", "lat", "lng", "radiusKm",
            "storeId", "availability");

    public static final int DEFAULT_RADIUS_KM = 25;
    static final String DEFAULT_COUNTRY = "LK";

    private static final Pattern SLUG = Pattern.compile("^[a-z0-9][a-z0-9-]{0,79}$");
    private static final Pattern ENUM_VALUE = Pattern.compile("^[A-Z][A-Z_]{1,29}$");
    private static final Pattern COUNTRY = Pattern.compile("^[A-Z]{2}$");

    private final CityGazetteer gazetteer;

    public CriteriaParser(CityGazetteer gazetteer) {
        this.gazetteer = gazetteer;
    }

    public SearchCriteria parse(Map<String, String> params) {
        String country = country(params.get("country"));
        SearchCriteria.Builder criteria = SearchCriteria.builder()
                .text(params.get("q"))
                .country(country)
                .category(slug("category", params.get("category")))
                .brand(slug("brand", params.get("brand")))
                .model(slug("model", params.get("model")))
                .bodyType(slug("body", params.get("body")))
                .fuelType(enumValue("fuel", params.get("fuel")))
                .transmission(enumValue("transmission", params.get("transmission")))
                .condition(enumValue("condition", params.get("condition")))
                .yearMin(integer("yearMin", params.get("yearMin")))
                .yearMax(integer("yearMax", params.get("yearMax")))
                .priceMin(amount("priceMin", params.get("priceMin")))
                .priceMax(amount("priceMax", params.get("priceMax")))
                .mileageMax(integer("mileageMax", params.get("mileageMax")))
                .city(params.get("city"))
                .storeId(uuid("storeId", params.get("storeId")))
                .availability(enumValue("availability", params.get("availability")));

        GeoPoint near = location(params, country);
        if (near != null) {
            Integer radius = integer("radiusKm", params.get("radiusKm"));
            criteria.near(near, radius == null ? DEFAULT_RADIUS_KM : radius);
        }
        return criteria.build();
    }

    /**
     * The filter parameters in a fixed order with blanks dropped, so equal searches have
     * equal strings: the cache key for shared results and the form a saved search is stored in.
     */
    public static String canonical(Map<String, String> params, List<String> extraKeys) {
        return Stream.concat(FILTER_KEYS.stream(), extraKeys.stream())
                .filter(key -> params.get(key) != null && !params.get(key).isBlank())
                .map(key -> key + "=" + URLEncoder.encode(params.get(key).trim(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    private GeoPoint location(Map<String, String> params, String country) {
        String near = slug("near", params.get("near"));
        String lat = params.get("lat");
        String lng = params.get("lng");
        if (near != null) {
            return gazetteer.bySlug(country == null ? DEFAULT_COUNTRY : country, near)
                    .orElseThrow(() -> new BadRequestException("UNKNOWN_PLACE", "We don't know a place called " + near,
                            Map.of("field", "near")))
                    .location();
        }
        boolean hasLat = lat != null && !lat.isBlank();
        boolean hasLng = lng != null && !lng.isBlank();
        if (hasLat != hasLng) {
            throw new BadRequestException("INVALID_LOCATION", "Send both lat and lng", Map.of("field", hasLat ? "lng" : "lat"));
        }
        return hasLat ? new GeoPoint(decimal("lat", lat), decimal("lng", lng)) : null;
    }

    private static String country(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String code = value.trim().toUpperCase(Locale.ROOT);
        if (!COUNTRY.matcher(code).matches()) {
            throw invalid("country", "Use a two-letter country code");
        }
        return code;
    }

    private static String slug(String field, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String slug = value.trim().toLowerCase(Locale.ROOT);
        if (!SLUG.matcher(slug).matches()) {
            throw invalid(field, "Not a valid " + field);
        }
        return slug;
    }

    /** {@code plugin-hybrid} (URL form) or {@code PLUGIN_HYBRID} (API form) to the enum name. */
    private static String enumValue(String field, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String name = value.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        if (!ENUM_VALUE.matcher(name).matches()) {
            throw invalid(field, "Not a valid " + field);
        }
        return name;
    }

    private static Integer integer(String field, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            int number = Integer.parseInt(value.trim());
            if (number < 0) {
                throw invalid(field, "Use a positive number");
            }
            return number;
        } catch (NumberFormatException e) {
            throw invalid(field, "Use a whole number");
        }
    }

    private static BigDecimal amount(String field, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            BigDecimal number = new BigDecimal(value.trim());
            if (number.signum() < 0) {
                throw invalid(field, "Use a positive amount");
            }
            return number;
        } catch (NumberFormatException e) {
            throw invalid(field, "Use a number");
        }
    }

    private static double decimal(String field, String value) {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            throw invalid(field, "Use a number");
        }
    }

    private static UUID uuid(String field, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException e) {
            throw invalid(field, "Not a valid ID");
        }
    }

    private static BadRequestException invalid(String field, String message) {
        return new BadRequestException("INVALID_FILTER", message, Map.of("field", field));
    }
}
