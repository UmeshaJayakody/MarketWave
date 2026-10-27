package com.marketwave.site;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Dealer stores and their websites: profiles, staff, the site document a dealer builds in
 * the page editor, its published versions, templates and the store blog.
 */
@SpringBootApplication
@EnableAsync
public class SiteServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SiteServiceApplication.class, args);
    }
}
