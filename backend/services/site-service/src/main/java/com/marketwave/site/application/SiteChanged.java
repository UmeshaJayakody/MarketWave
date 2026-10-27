package com.marketwave.site.application;

/**
 * Something visitors see on a store's website changed (published version, profile, blog).
 * Handled after commit: the cached site is evicted and the frontend told to re-render.
 */
public record SiteChanged(String handle) {
}
