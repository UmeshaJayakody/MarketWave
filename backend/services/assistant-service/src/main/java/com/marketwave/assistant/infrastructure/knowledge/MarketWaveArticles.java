package com.marketwave.assistant.infrastructure.knowledge;

import com.marketwave.assistant.application.port.ArticleSource;
import com.marketwave.assistant.domain.Article;
import com.marketwave.assistant.infrastructure.clients.Json;
import com.marketwave.assistant.infrastructure.clients.MarketplaceApis.SiteApi;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * MarketWave's help, written for the assistant and shipped with it ({@code knowledge/help/*.md},
 * each with a title and the page to send readers to), and the published guides from site-service.
 */
@Component
public class MarketWaveArticles implements ArticleSource {

    private static final Pattern FRONT_MATTER = Pattern.compile("\\A---\\s*\\n(.*?)\\n---\\s*\\n", Pattern.DOTALL);
    private static final int PAGE_SIZE = 24;

    private final SiteApi site;

    public MarketWaveArticles(SiteApi site) {
        this.site = site;
    }

    @Override
    public List<Article> help() {
        try {
            Resource[] files = new PathMatchingResourcePatternResolver().getResources("classpath:knowledge/help/*.md");
            return Arrays.stream(files)
                    .sorted(Comparator.comparing(Resource::getFilename))
                    .map(MarketWaveArticles::help)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't read the assistant's help articles", e);
        }
    }

    static Article help(Resource file) {
        try {
            String text = file.getContentAsString(StandardCharsets.UTF_8).replace("\r\n", "\n");
            Matcher header = FRONT_MATTER.matcher(text);
            if (!header.find()) {
                throw new IllegalStateException(file.getFilename() + " needs a header with its title and href");
            }
            Map<String, String> fields = header.group(1).lines()
                    .filter(line -> line.contains(":"))
                    .collect(Collectors.toMap(line -> line.substring(0, line.indexOf(':')).strip(),
                            line -> line.substring(line.indexOf(':') + 1).strip()));
            String name = file.getFilename().replaceFirst("\\.md$", "");
            return new Article(Article.Source.HELP, "help:" + name, fields.get("title"), fields.get("href"),
                    text.substring(header.end()).strip());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public List<Article> publishedGuides() {
        List<Article> guides = new ArrayList<>();
        for (int page = 0; ; page++) {
            List<JsonNode> items = Json.items(site.guides(page, PAGE_SIZE));
            for (JsonNode item : items) {
                JsonNode guide = site.guide(Json.text(item, "slug"));
                guides.add(guide(Json.text(guide, "id"), Json.text(guide, "slug"), Json.text(guide, "title"),
                        Json.text(guide, "excerpt"), Json.text(guide, "body")));
            }
            if (items.size() < PAGE_SIZE) {
                return guides;
            }
        }
    }

    /** A guide as the assistant quotes it: its summary first, then the article. */
    public static Article guide(String id, String slug, String title, String excerpt, String body) {
        String text = excerpt == null || excerpt.isBlank() ? body : excerpt.strip() + "\n\n" + body;
        return new Article(Article.Source.GUIDE, "guide:" + id, title, "/guides/" + slug, text);
    }
}
