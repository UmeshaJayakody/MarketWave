package com.marketwave.site.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.site.application.StoreViews.TemplateView;
import com.marketwave.site.domain.document.SiteDocumentValidator;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The starter templates (classpath:templates/*.json). Each is validated when the service
 * starts, so a broken template fails the deployment instead of a dealer's onboarding.
 * Text may contain {{storeName}}, {{city}} and {{phone}}, filled in for each store.
 */
@Component
public class TemplateCatalog {

    public static final String DEFAULT_TEMPLATE = "marketwave";
    private static final List<String> ORDER = List.of("marketwave", "showroom", "classic", "bold", "minimal", "family");

    private final Map<String, ObjectNode> templates = new LinkedHashMap<>();

    public TemplateCatalog(JsonMapper json) {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources("classpath:templates/*.json");
            Arrays.sort(resources, Comparator.comparingInt(r -> {
                int index = ORDER.indexOf(r.getFilename() == null ? "" : r.getFilename().replace(".json", ""));
                return index < 0 ? ORDER.size() : index;
            }));
            for (Resource resource : resources) {
                try (InputStream in = resource.getInputStream()) {
                    ObjectNode template = (ObjectNode) json.readTree(in);
                    SiteDocumentValidator.validate(template.get("document"));
                    templates.put(template.get("id").asString(), template);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load site templates", e);
        }
        if (!templates.containsKey(DEFAULT_TEMPLATE)) {
            throw new IllegalStateException("The default site template '" + DEFAULT_TEMPLATE + "' is missing");
        }
    }

    public List<TemplateView> list() {
        return templates.values().stream().map(template -> {
            JsonNode theme = template.path("document").path("theme");
            return new TemplateView(template.get("id").asString(), template.get("name").asString(),
                    template.get("description").asString(), theme.path("primary").asString(),
                    theme.path("accent").asString(), theme.path("mode").asString(), theme.path("font").asString());
        }).toList();
    }

    /** A copy of the template's document with the store's details filled in. */
    public ObjectNode instantiate(String templateId, Map<String, String> values) {
        ObjectNode template = templates.get(templateId == null ? DEFAULT_TEMPLATE : templateId);
        if (template == null) {
            throw new BadRequestException("UNKNOWN_TEMPLATE", "There is no template called " + templateId);
        }
        ObjectNode document = (ObjectNode) template.get("document").deepCopy();
        fill(document, values);
        return document;
    }

    /** Replaces placeholders in every text value, then tidies separators left by empty values. */
    private static void fill(JsonNode node, Map<String, String> values) {
        if (node instanceof ObjectNode object) {
            for (Map.Entry<String, JsonNode> property : List.copyOf(object.properties())) {
                if (property.getValue().isString()) {
                    object.set(property.getKey(), StringNode.valueOf(replace(property.getValue().stringValue(), values)));
                } else {
                    fill(property.getValue(), values);
                }
            }
        } else if (node instanceof ArrayNode array) {
            for (int i = 0; i < array.size(); i++) {
                if (array.get(i).isString()) {
                    array.set(i, StringNode.valueOf(replace(array.get(i).stringValue(), values)));
                } else {
                    fill(array.get(i), values);
                }
            }
        }
    }

    private static String replace(String text, Map<String, String> values) {
        String result = text;
        for (Map.Entry<String, String> value : values.entrySet()) {
            result = result.replace("{{" + value.getKey() + "}}", value.getValue() == null ? "" : value.getValue());
        }
        return result.replaceAll("( · )+$", "").replaceAll("^( · )+", "").replace(" ·  · ", " · ").strip();
    }
}
