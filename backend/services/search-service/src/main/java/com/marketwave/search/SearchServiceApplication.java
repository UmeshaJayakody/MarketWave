package com.marketwave.search;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The query side of the marketplace (CQRS): a read model of live ads built from listing
 * events, searched by keywords, filters, facets and distance; plus saved searches that
 * alert their owners when a matching ad goes live.
 */
@SpringBootApplication
public class SearchServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SearchServiceApplication.class, args);
    }
}
