package com.marketwave.search.application.port;

import com.marketwave.commons.core.paging.Cursor;
import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.search.application.SearchViews.SearchStats;
import com.marketwave.search.application.SearchViews.Suggestion;
import com.marketwave.search.domain.Facets;
import com.marketwave.search.domain.SearchCriteria;
import com.marketwave.search.domain.SearchHit;
import com.marketwave.search.domain.SortOrder;

import java.util.List;

/** Reads from the read model. */
public interface SearchIndex {

    /**
     * One page of live ads matching the criteria, keyset-paginated in the given order.
     * {@code fuzzy} matches keywords by spelling similarity instead of full text.
     */
    CursorPage<SearchHit> search(SearchCriteria criteria, SortOrder sort, Cursor after, int limit, boolean fuzzy);

    Facets facets(SearchCriteria criteria, boolean fuzzy);

    /** Makes and make/model pairs whose names start with or resemble the input. */
    List<Suggestion> suggest(String input, String country, int limit);

    SearchStats stats(String country);
}
