package com.marketwave.search.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.search.application.SearchViews.SavedSearchView;
import com.marketwave.search.domain.SavedSearch;
import com.marketwave.search.domain.SavedSearchRepository;
import com.marketwave.search.domain.SearchCriteria;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SavedSearchService {

    public static final int MAX_PER_USER = 20;

    private final SavedSearchRepository searches;
    private final CriteriaParser parser;

    public SavedSearchService(SavedSearchRepository searches, CriteriaParser parser) {
        this.searches = searches;
        this.parser = parser;
    }

    @Transactional
    public SavedSearchView save(UUID userId, String name, Map<String, String> params, boolean alertsEnabled) {
        if (searches.countByUserId(userId) >= MAX_PER_USER) {
            throw new BusinessRuleException("SAVED_SEARCH_LIMIT",
                    "You can keep up to " + MAX_PER_USER + " saved searches. Delete one to save another.");
        }
        SearchCriteria criteria = parser.parse(params);
        requireSomething(criteria);
        String query = CriteriaParser.canonical(params, List.of("sort"));
        return view(searches.save(new SavedSearch(userId, name, query, criteria, alertsEnabled)));
    }

    @Transactional(readOnly = true)
    public List<SavedSearchView> list(UUID userId) {
        return searches.findByUserIdOrderByCreatedAtDesc(userId).stream().map(SavedSearchService::view).toList();
    }

    @Transactional
    public SavedSearchView update(UUID userId, UUID id, String name, Boolean alertsEnabled) {
        SavedSearch search = loadOwned(userId, id);
        if (name != null) {
            search.rename(name);
        }
        if (alertsEnabled != null) {
            search.setAlertsEnabled(alertsEnabled);
        }
        return view(search);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        searches.delete(loadOwned(userId, id));
    }

    /** Someone else's saved search is reported as missing, not forbidden, so IDs reveal nothing. */
    private SavedSearch loadOwned(UUID userId, UUID id) {
        return searches.findById(id).filter(search -> search.isOwnedBy(userId))
                .orElseThrow(() -> new NotFoundException("Saved search", id));
    }

    /** A search with no criteria would alert on every new ad. */
    private static void requireSomething(SearchCriteria criteria) {
        SearchCriteria none = SearchCriteria.builder().country(criteria.country()).build();
        if (criteria.equals(none)) {
            throw new BusinessRuleException("SAVED_SEARCH_EMPTY", "Choose at least one filter or keyword before saving a search");
        }
    }

    private static SavedSearchView view(SavedSearch search) {
        return new SavedSearchView(search.getId(), search.getName(), search.getQueryString(), search.isAlertsEnabled(),
                search.getMatchCount(), search.getLastMatchedAt(), search.getCreatedAt());
    }
}
