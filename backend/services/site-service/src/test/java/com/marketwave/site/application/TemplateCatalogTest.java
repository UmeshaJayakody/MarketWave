package com.marketwave.site.application;

import com.marketwave.commons.core.error.BadRequestException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TemplateCatalogTest {

    private final TemplateCatalog catalog = new TemplateCatalog(JsonMapper.builder().build());

    @Test
    void listsTheStarterTemplatesInOrder() {
        assertThat(catalog.list()).extracting(StoreViews.TemplateView::id)
                .containsExactly("marketwave", "showroom", "classic", "bold", "minimal", "family");
    }

    @Test
    void fillsInTheStoreDetails() {
        ObjectNode document = catalog.instantiate("showroom", Map.of("storeName", "Toyota Lanka", "city", "Kandy",
                "phone", "081 222 3333"));

        assertThat(document.at("/pages/0/blocks/0/props/heading").stringValue()).isEqualTo("Quality vehicles in Kandy");
        assertThat(document.at("/footer/text").stringValue()).isEqualTo("Toyota Lanka · Kandy · 081 222 3333");
        assertThat(document.toString()).doesNotContain("{{");
    }

    @Test
    void newStoresStartFromTheMarketWaveLook() {
        ObjectNode document = catalog.instantiate(null, Map.of("storeName", "Kandy Hill Autos", "city", "Kandy",
                "phone", "081 222 3333"));

        assertThat(document.at("/theme/font").stringValue()).isEqualTo("hanken");
        assertThat(document.at("/theme/radius").stringValue()).isEqualTo("none");
        assertThat(document.at("/pages/0/blocks/0/props/background").stringValue()).isEqualTo("cover");
        assertThat(document.at("/pages/0/blocks/0/props/eyebrow").stringValue()).isEqualTo("Kandy");
        assertThat(document.at("/pages/1/slug").stringValue()).isEqualTo("stock");
    }

    @Test
    void tidiesSeparatorsLeftByMissingDetails() {
        ObjectNode document = catalog.instantiate("minimal", Map.of("storeName", "Auto Hub", "city", "", "phone", ""));
        assertThat(document.at("/footer/text").stringValue()).isEqualTo("Auto Hub");
    }

    @Test
    void rejectsUnknownTemplates() {
        assertThatThrownBy(() -> catalog.instantiate("neon", Map.of())).isInstanceOf(BadRequestException.class);
    }
}
