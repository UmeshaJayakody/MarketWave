package com.marketwave.assistant.domain;

/**
 * Something the assistant can quote: one of MarketWave's help articles (shipped with the
 * service) or a published guide (from site-service's events).
 *
 * @param key  "help:posting-ads", "guide:{uuid}"
 * @param href the page a reader is sent to: "/pricing", "/guides/{slug}"
 */
public record Article(Source source, String key, String title, String href, String body) {

    public enum Source { HELP, GUIDE }
}
