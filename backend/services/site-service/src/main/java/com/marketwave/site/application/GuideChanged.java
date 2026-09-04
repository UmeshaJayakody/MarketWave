package com.marketwave.site.application;

/**
 * What readers see in Reviews & guides changed (a guide published, edited while live,
 * unpublished or deleted). Handled after commit: the frontend is told to re-render the
 * guide pages.
 */
public record GuideChanged(String slug) {
}
