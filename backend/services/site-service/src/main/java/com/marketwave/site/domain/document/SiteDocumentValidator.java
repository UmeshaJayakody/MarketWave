package com.marketwave.site.domain.document;

import com.marketwave.commons.core.error.BadRequestException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static com.marketwave.site.domain.document.FieldSpec.checkObject;
import static com.marketwave.site.domain.document.FieldSpec.text;

/**
 * Checks a whole site document and returns its normalized form: known properties only,
 * text trimmed, every problem reported at once with its path so the editor can point at it.
 * <pre>
 * { "schemaVersion": 1,
 *   "theme":  { "primary": "#1d4ed8", "accent": "#f97316", "mode": "light", "font": "inter", "radius": "md" },
 *   "pages":  [ { "slug": "", "title": "Home", "showInNav": true, "seo": { "title": "...", "description": "..." },
 *                 "blocks": [ { "id": "hero-1", "type": "HERO", "props": { "heading": "..." } } ] } ],
 *   "footer": { "text": "..." },
 *   "features": { "accounts": true, "preorders": true, "chat": true, "saved": true, "notifications": true,
 *                 "prices": true, "whatsapp": true, "phone": true },
 *   "accounts": { "signIn": { "image": "https://...", "headline": "...", "text": "..." }, "signUp": { ... },
 *                 "area": { "welcome": "...", "text": "...", "image": "https://..." } },
 *   "emails":   { "signOff": "..." } }
 * </pre>
 * A switch left out of {@code features} is on, so sites saved before it existed keep working.
 */
public final class SiteDocumentValidator {

    public static final int SCHEMA_VERSION = 1;
    public static final int MAX_PAGES = 12;
    public static final int MAX_BLOCKS_PER_PAGE = 40;
    public static final int MAX_DOCUMENT_CHARS = 200_000;

    /** Paths the site renderer itself serves, including the customer's sign-in and account pages. */
    public static final Set<String> RESERVED_SLUGS = Set.of("vehicles", "blog", "api", "sitemap.xml", "robots.txt",
            "login", "register", "forgot-password", "reset-password", "verify-email", "account");

    /** What a dealer can switch on or off on their site; each is on unless set to false. */
    public static final List<String> FEATURES = List.of("accounts", "preorders", "chat", "saved", "notifications",
            "prices", "whatsapp", "phone");

    private static final Pattern PAGE_SLUG = Pattern.compile("^[a-z0-9][a-z0-9-]{0,39}$");
    private static final Pattern BLOCK_ID = Pattern.compile("^[A-Za-z0-9_-]{1,40}$");
    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

    private static final List<FieldSpec> THEME = List.of(
            new FieldSpec.Color("primary", true),
            new FieldSpec.Color("accent", true),
            new FieldSpec.Choice("mode", true, List.of("light", "dark")),
            new FieldSpec.Choice("font", true, List.of("inter", "poppins", "montserrat", "playfair", "hanken")),
            new FieldSpec.Choice("radius", true, List.of("none", "sm", "md", "lg", "full")));

    private static final List<FieldSpec> SEO = List.of(text("title", 70), text("description", 160));

    private static final List<FieldSpec> AUTH_PAGE = List.of(
            new FieldSpec.Image("image", false), text("headline", 80), FieldSpec.longText("text", 300));

    private static final List<FieldSpec> ACCOUNTS = List.of(
            new FieldSpec.Group("signIn", AUTH_PAGE),
            new FieldSpec.Group("signUp", AUTH_PAGE),
            new FieldSpec.Group("area", List.of(
                    text("welcome", 80), FieldSpec.longText("text", 300), new FieldSpec.Image("image", false))));

    private static final List<FieldSpec> EMAILS = List.of(FieldSpec.longText("signOff", 200));

    private SiteDocumentValidator() {
    }

    /** The normalized document; throws a 400 listing every violation if there is any. */
    public static ObjectNode validate(JsonNode document) {
        List<Violation> violations = new ArrayList<>();
        ObjectNode normalized = check(document, violations);
        if (!violations.isEmpty()) {
            throw new BadRequestException("INVALID_SITE_DOCUMENT",
                    violations.size() == 1 ? "The site has a problem: " + violations.getFirst()
                            : "The site has " + violations.size() + " problems",
                    Map.of("violations", violations.stream().map(Violation::toString).limit(50).toList()));
        }
        return normalized;
    }

    static ObjectNode check(JsonNode document, List<Violation> violations) {
        ObjectNode normalized = NODES.objectNode();
        if (document == null || !document.isObject()) {
            violations.add(new Violation("$", "must be an object"));
            return normalized;
        }
        if (document.path("schemaVersion").intValue(0) != SCHEMA_VERSION) {
            violations.add(new Violation("schemaVersion", "must be " + SCHEMA_VERSION));
        }
        normalized.put("schemaVersion", SCHEMA_VERSION);

        JsonNode theme = document.path("theme");
        if (!theme.isObject()) {
            violations.add(new Violation("theme", "is required"));
        } else {
            normalized.set("theme", checkObject(THEME, theme, "theme", violations));
        }

        normalized.set("pages", pages(document.path("pages"), violations));

        JsonNode footer = document.path("footer");
        normalized.set("footer", footer.isObject()
                ? checkObject(List.of(FieldSpec.longText("text", 300)), footer, "footer", violations)
                : NODES.objectNode());
        normalized.set("features", section("features",
                FEATURES.stream().<FieldSpec>map(FieldSpec.Bool::new).toList(), document, violations));
        normalized.set("accounts", section("accounts", ACCOUNTS, document, violations));
        normalized.set("emails", section("emails", EMAILS, document, violations));
        return normalized;
    }

    /** An optional settings object: empty when left out. */
    private static ObjectNode section(String name, List<FieldSpec> fields, JsonNode document, List<Violation> violations) {
        JsonNode value = document.path(name);
        if (value.isMissingNode() || value.isNull()) {
            return NODES.objectNode();
        }
        if (!value.isObject()) {
            violations.add(new Violation(name, "must be an object"));
            return NODES.objectNode();
        }
        return checkObject(fields, value, name, violations);
    }

    /** Whether a feature is on in a (normalized) document. */
    public static boolean featureOn(JsonNode document, String feature) {
        return document != null && document.path("features").path(feature).booleanValue(true);
    }

    private static ArrayNode pages(JsonNode pages, List<Violation> violations) {
        ArrayNode normalized = NODES.arrayNode();
        if (!pages.isArray() || pages.isEmpty()) {
            violations.add(new Violation("pages", "must have at least the home page"));
            return normalized;
        }
        if (pages.size() > MAX_PAGES) {
            violations.add(new Violation("pages", "can have at most " + MAX_PAGES + " pages"));
            return normalized;
        }
        Set<String> slugs = new HashSet<>();
        Set<String> blockIds = new HashSet<>();
        for (int i = 0; i < pages.size(); i++) {
            String path = "pages[" + i + "]";
            JsonNode page = pages.get(i);
            if (!page.isObject()) {
                violations.add(new Violation(path, "must be an object"));
                continue;
            }
            String slug = page.path("slug").asString("").strip();
            if (i == 0 && !slug.isEmpty()) {
                violations.add(new Violation(path + ".slug", "the first page is the home page and has no slug"));
            } else if (i > 0 && (!PAGE_SLUG.matcher(slug).matches() || RESERVED_SLUGS.contains(slug))) {
                violations.add(new Violation(path + ".slug", "must be lower-case letters, digits and dashes, and not "
                        + RESERVED_SLUGS));
            } else if (!slugs.add(slug)) {
                violations.add(new Violation(path + ".slug", "is used by another page"));
            }

            ObjectNode normalizedPage = NODES.objectNode();
            normalizedPage.put("slug", slug);
            JsonNode title = FieldSpec.requiredText("title", 60).check(page.get("title"), path + ".title", violations);
            normalizedPage.set("title", title == null ? NODES.stringNode("") : title);
            normalizedPage.put("showInNav", page.path("showInNav").booleanValue(true));
            normalizedPage.set("seo", page.path("seo").isObject()
                    ? checkObject(SEO, page.path("seo"), path + ".seo", violations) : NODES.objectNode());
            normalizedPage.set("blocks", blocks(page.path("blocks"), path + ".blocks", blockIds, violations));
            normalized.add(normalizedPage);
        }
        return normalized;
    }

    private static ArrayNode blocks(JsonNode blocks, String path, Set<String> blockIds, List<Violation> violations) {
        ArrayNode normalized = NODES.arrayNode();
        if (blocks.isMissingNode() || blocks.isNull()) {
            return normalized;
        }
        if (!blocks.isArray() || blocks.size() > MAX_BLOCKS_PER_PAGE) {
            violations.add(new Violation(path, "must be a list of at most " + MAX_BLOCKS_PER_PAGE + " blocks"));
            return normalized;
        }
        for (int i = 0; i < blocks.size(); i++) {
            String blockPath = path + "[" + i + "]";
            JsonNode block = blocks.get(i);
            String id = block.path("id").asString("");
            if (!BLOCK_ID.matcher(id).matches()) {
                violations.add(new Violation(blockPath + ".id", "must be 1-40 letters, digits, - or _"));
            } else if (!blockIds.add(id)) {
                violations.add(new Violation(blockPath + ".id", "is used by another block"));
            }
            BlockType type;
            try {
                type = BlockType.valueOf(block.path("type").asString(""));
            } catch (IllegalArgumentException e) {
                violations.add(new Violation(blockPath + ".type", "is not a known block"));
                continue;
            }
            ObjectNode normalizedBlock = NODES.objectNode();
            normalizedBlock.put("id", id);
            normalizedBlock.put("type", type.name());
            JsonNode props = block.path("props");
            normalizedBlock.set("props", checkObject(type.fields(), props.isObject() ? props : NODES.objectNode(),
                    blockPath + ".props", violations));
            normalized.add(normalizedBlock);
        }
        return normalized;
    }
}
