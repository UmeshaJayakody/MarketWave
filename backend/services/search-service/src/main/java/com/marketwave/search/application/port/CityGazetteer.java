package com.marketwave.search.application.port;

import com.marketwave.search.domain.City;
import com.marketwave.search.domain.GeoPoint;

import java.util.List;
import java.util.Optional;

public interface CityGazetteer {

    Optional<City> bySlug(String country, String slug);

    /** The city a free-text name refers to ("kandy", "Kandi"), if it is close enough to one. */
    Optional<City> resolve(String country, String name);

    /** Cities whose names start with or resemble the input, for the location picker. */
    List<City> search(String input, String country, int limit);

    Optional<City> nearest(GeoPoint point);
}
