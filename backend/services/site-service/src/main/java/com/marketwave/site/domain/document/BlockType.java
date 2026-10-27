package com.marketwave.site.domain.document;

import com.marketwave.site.domain.document.FieldSpec.Bool;
import com.marketwave.site.domain.document.FieldSpec.Choice;
import com.marketwave.site.domain.document.FieldSpec.Image;
import com.marketwave.site.domain.document.FieldSpec.Items;
import com.marketwave.site.domain.document.FieldSpec.Link;
import com.marketwave.site.domain.document.FieldSpec.Number;

import java.util.List;

import static com.marketwave.site.domain.document.FieldSpec.longText;
import static com.marketwave.site.domain.document.FieldSpec.requiredLongText;
import static com.marketwave.site.domain.document.FieldSpec.requiredText;
import static com.marketwave.site.domain.document.FieldSpec.text;

/**
 * The blocks a dealer can put on a page, and the props each accepts. The frontend's block
 * registry renders the same types; this is the authority on what may be stored.
 * Store details (address, hours, phone) come from the store profile at render time, so a
 * changed phone number updates every block without republishing.
 */
public enum BlockType {

    /**
     * The opening banner. Behind the text: the image when there is one; otherwise the
     * background choice: the store's own cover photo ("cover", falling back to "night" when
     * the store has none), a dark band ("night"), or the theme colour ("brand", the default).
     */
    HERO(text("eyebrow", 40), requiredText("heading", 80), text("subheading", 200), new Image("image", false),
            new Choice("background", false, List.of("brand", "night", "cover")),
            text("primaryLabel", 30), new Link("primaryLink", false), text("secondaryLabel", 30),
            new Link("secondaryLink", false), new Choice("align", false, List.of("left", "center")),
            new Number("overlay", false, 0, 80), new Choice("height", false, List.of("medium", "large"))),

    /** The store's live ads, optionally with make and sort filters. */
    INVENTORY(text("eyebrow", 40), text("heading", 80), new Number("limit", false, 3, 48), new Bool("showFilters"),
            new Choice("sort", false, List.of("newest", "price-low", "price-high", "year-newest"))),

    /** A row of the newest (or cheapest...) ads, linking to the full stock page. */
    FEATURED(text("eyebrow", 40), text("heading", 80), text("subheading", 200), new Number("limit", false, 2, 12),
            new Choice("sort", false, List.of("newest", "price-low", "price-high", "year-newest")),
            text("linkLabel", 30), new Link("link", false)),

    RICH_TEXT(text("heading", 80), longText("body", 5000), new Choice("align", false, List.of("left", "center")),
            new Choice("width", false, List.of("narrow", "wide"))),

    GALLERY(text("heading", 80), new Number("columns", false, 2, 4),
            new Items("images", 24, List.of(new Image("url", true), text("caption", 120)))),

    TESTIMONIALS(text("eyebrow", 40), text("heading", 80),
            new Items("items", 12, List.of(requiredLongText("quote", 500), requiredText("name", 60), text("detail", 80),
                    new Number("rating", false, 1, 5)))),

    /** Phone, WhatsApp, email, address and a map, from the store profile. */
    CONTACT(text("heading", 80), longText("text", 500), new Bool("showMap"), new Bool("showWhatsApp")),

    /** Opening hours from the store profile. */
    HOURS(text("heading", 80), text("note", 200)),

    TEAM(text("heading", 80),
            new Items("members", 12, List.of(requiredText("name", 60), text("role", 60), new Image("photo", false),
                    text("phone", 30)))),

    FAQ(text("eyebrow", 40), text("heading", 80),
            new Items("items", 20, List.of(requiredText("question", 200), requiredLongText("answer", 1000)))),

    CTA(requiredText("heading", 80), text("text", 200), text("buttonLabel", 30), new Link("buttonLink", false),
            new Choice("style", false, List.of("primary", "accent", "dark"))),

    STATS(text("eyebrow", 40), text("heading", 80),
            new Items("items", 6, List.of(requiredText("value", 20), requiredText("label", 60)))),

    /** The makes in the store's stock, linking to filtered stock. */
    BRANDS(text("heading", 80), text("text", 200)),

    FINANCE_CALCULATOR(text("heading", 80), text("text", 200), new Number("interestRate", false, 0, 40),
            new Number("maxYears", false, 1, 10), new Number("downPaymentPercent", false, 0, 90)),

    BLOG_POSTS(text("heading", 80), new Number("limit", false, 1, 12));

    private final List<FieldSpec> fields;

    BlockType(FieldSpec... fields) {
        this.fields = List.of(fields);
    }

    public List<FieldSpec> fields() {
        return fields;
    }
}
