package com.marketwave.commerce.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PricingRuleRepository extends JpaRepository<PricingRule, UUID> {

    /**
     * The rule in force for a category in a month: the newest one that has started, a rule for
     * the category itself winning over the country's default.
     */
    @Query("""
            select r from PricingRule r
            where r.country = :country and (r.categoryId = :categoryId or r.categoryId is null)
              and r.effectiveFrom <= :month
            order by case when r.categoryId is null then 1 else 0 end, r.effectiveFrom desc
            """)
    List<PricingRule> findApplicable(String country, int categoryId, LocalDate month, Limit limit);

    default Optional<PricingRule> findInForce(String country, int categoryId, LocalDate month) {
        return findApplicable(country, categoryId, month, Limit.of(1)).stream().findFirst();
    }

    List<PricingRule> findByCountryOrderByCategoryIdAscEffectiveFromDesc(String country);

    List<PricingRule> findAllByOrderByCountryAscCategoryIdAscEffectiveFromDesc();

    Optional<PricingRule> findByCountryAndCategoryIdAndEffectiveFrom(String country, Integer categoryId, LocalDate month);

    Optional<PricingRule> findByCountryAndCategoryIdIsNullAndEffectiveFrom(String country, LocalDate month);

    default Optional<PricingRule> findExact(String country, Integer categoryId, LocalDate month) {
        return categoryId == null
                ? findByCountryAndCategoryIdIsNullAndEffectiveFrom(country, month)
                : findByCountryAndCategoryIdAndEffectiveFrom(country, categoryId, month);
    }
}
