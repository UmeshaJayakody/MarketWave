package com.marketwave.listing.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.paging.Cursor;
import com.marketwave.listing.domain.AdStatus;
import com.marketwave.listing.domain.FuelType;
import com.marketwave.listing.domain.Transmission;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleCondition;
import jakarta.persistence.criteria.Path;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;

/**
 * Filters for the public ad feed, built into a JPA {@link Specification} (Criteria API):
 * each filter adds a predicate only when it is set, so one query covers every combination
 * without string-built SQL. Full-text, geo and semantic search live in search-service.
 */
public record AdSearch(
        String text,
        Integer categoryId,
        Integer brandId,
        Integer modelId,
        Integer bodyTypeId,
        Integer yearMin,
        Integer yearMax,
        BigDecimal priceMin,
        BigDecimal priceMax,
        Integer mileageMax,
        FuelType fuelType,
        Transmission transmission,
        VehicleCondition condition,
        String country,
        String city,
        UUID storeId,
        UUID ownerId,
        SortOrder sort) {

    /** Every order ends with the ID as a tie-breaker, which keeps keyset pagination exact. */
    public enum SortOrder {
        NEWEST("publishedAt", Sort.Direction.DESC, Instant::parse),
        PRICE_LOW("price", Sort.Direction.ASC, BigDecimal::new),
        PRICE_HIGH("price", Sort.Direction.DESC, BigDecimal::new),
        YEAR_NEWEST("manufactureYear", Sort.Direction.DESC, Integer::valueOf);

        private final String property;
        private final Sort.Direction direction;
        private final Function<String, ? extends Comparable<?>> parser;

        SortOrder(String property, Sort.Direction direction, Function<String, ? extends Comparable<?>> parser) {
            this.property = property;
            this.direction = direction;
            this.parser = parser;
        }

        public Sort sort() {
            return Sort.by(direction, property).and(Sort.by(direction, "id"));
        }

        public Cursor cursorOf(VehicleAd ad) {
            Object value = switch (this) {
                case NEWEST -> ad.getPublishedAt();
                case PRICE_LOW, PRICE_HIGH -> ad.getPrice().toPlainString();
                case YEAR_NEWEST -> ad.getManufactureYear();
            };
            return new Cursor(String.valueOf(value), ad.getId());
        }

        /** Rows strictly after the cursor in this order: (value, id) beyond (cursorValue, cursorId). */
        @SuppressWarnings({"unchecked", "rawtypes"})
        Specification<VehicleAd> after(Cursor cursor) {
            Comparable value;
            try {
                value = parser.apply(cursor.sortValue());
            } catch (RuntimeException e) {
                throw new BadRequestException("INVALID_CURSOR", "The pagination cursor does not match the sort order");
            }
            boolean ascending = direction == Sort.Direction.ASC;
            return (root, query, cb) -> {
                Path<Comparable> field = root.get(property);
                Path<UUID> id = root.get("id");
                return ascending
                        ? cb.or(cb.greaterThan(field, value), cb.and(cb.equal(field, value), cb.greaterThan(id, cursor.id())))
                        : cb.or(cb.lessThan(field, value), cb.and(cb.equal(field, value), cb.lessThan(id, cursor.id())));
            };
        }
    }

    public AdSearch {
        sort = sort == null ? SortOrder.NEWEST : sort;
    }

    /** Live ads only, plus the filters that are set. */
    Specification<VehicleAd> toSpecification() {
        List<Specification<VehicleAd>> filters = new ArrayList<>();
        filters.add(equal("status", AdStatus.ACTIVE));
        filters.add(equal("categoryId", categoryId));
        filters.add(equal("brandId", brandId));
        filters.add(equal("modelId", modelId));
        filters.add(equal("bodyTypeId", bodyTypeId));
        filters.add(equal("fuelType", fuelType));
        filters.add(equal("transmission", transmission));
        filters.add(equal("condition", condition));
        filters.add(equal("country", country == null ? null : country.toUpperCase(Locale.ROOT)));
        filters.add(equal("storeId", storeId));
        filters.add(equal("ownerId", ownerId));
        filters.add(between("manufactureYear", yearMin, yearMax));
        filters.add(between("price", priceMin, priceMax));
        filters.add(between("mileageKm", null, mileageMax));
        if (city != null && !city.isBlank()) {
            String value = city.trim().toLowerCase(Locale.ROOT);
            filters.add((root, query, cb) -> cb.equal(cb.lower(root.get("city")), value));
        }
        if (text != null && !text.isBlank()) {
            String pattern = "%" + text.trim().toLowerCase(Locale.ROOT).replace("%", "\\%").replace("_", "\\_") + "%";
            filters.add((root, query, cb) -> cb.like(cb.lower(root.get("title")), pattern, '\\'));
        }
        return Specification.allOf(filters);
    }

    private static Specification<VehicleAd> equal(String property, Object value) {
        return value == null ? Specification.unrestricted() : (root, query, cb) -> cb.equal(root.get(property), value);
    }

    private static <T extends Comparable<? super T>> Specification<VehicleAd> between(String property, T min, T max) {
        if (min == null && max == null) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> {
            Path<T> path = root.get(property);
            if (min != null && max != null) {
                return cb.between(path, min, max);
            }
            return min != null ? cb.greaterThanOrEqualTo(path, min) : cb.lessThanOrEqualTo(path, max);
        };
    }
}
