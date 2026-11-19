package com.marketwave.assistant.application.port;

import com.marketwave.assistant.domain.Article;

import java.util.List;

/** Where articles come from when they're synced whole: the help shipped with the service, the guides site-service publishes. */
public interface ArticleSource {

    List<Article> help();

    /** Every published guide with its text; fails when site-service can't be reached. */
    List<Article> publishedGuides();
}
