package com.marketwave.search.domain;

/** An entry in the gazetteer. */
public record City(String country, String slug, String name, String district, GeoPoint location) {
}
