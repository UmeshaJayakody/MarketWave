package com.marketwave.site.domain.document;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * One property a block accepts, and how to check it. Each spec validates and normalizes its
 * own value (trimming text, dropping what it does not know), and {@link Items} holds specs
 * of its own, so a block's props are checked by one recursive walk (Composite pattern).
 * <p>
 * The values are only ever rendered as text or as attributes React escapes: no spec lets
 * HTML or script through, and links and images accept only safe schemes.
 */
public sealed interface FieldSpec {

    String name();

    boolean required();

    /** The normalized value, or null to leave the property out. Problems go to {@code violations}. */
    JsonNode check(JsonNode value, String path, List<Violation> violations);

    JsonNodeFactory NODES = JsonNodeFactory.instance;

    static Text text(String name, int max) {
        return new Text(name, max, false, false);
    }

    static Text requiredText(String name, int max) {
        return new Text(name, max, true, false);
    }

    /** Several lines; the renderer keeps line breaks. */
    static Text longText(String name, int max) {
        return new Text(name, max, false, true);
    }

    static Text requiredLongText(String name, int max) {
        return new Text(name, max, true, true);
    }

    private static boolean absent(JsonNode value) {
        return value == null || value.isNull() || value.isMissingNode() || (value.isString() && value.stringValue().isBlank());
    }

    private static JsonNode missing(FieldSpec spec, String path, List<Violation> violations) {
        if (spec.required()) {
            violations.add(new Violation(path, "is required"));
        }
        return null;
    }

    record Text(String name, int max, boolean required, boolean multiline) implements FieldSpec {
        @Override
        public JsonNode check(JsonNode value, String path, List<Violation> violations) {
            if (absent(value)) {
                return missing(this, path, violations);
            }
            if (!value.isString()) {
                violations.add(new Violation(path, "must be text"));
                return null;
            }
            String text = value.stringValue().strip();
            if (!multiline) {
                text = text.replaceAll("\\s+", " ");
            }
            if (text.length() > max) {
                violations.add(new Violation(path, "must be at most " + max + " characters"));
                return null;
            }
            return NODES.stringNode(text);
        }
    }

    /** Internal paths, https/http, mailto and tel. Never javascript: or data:. */
    record Link(String name, boolean required) implements FieldSpec {
        private static final Set<String> SCHEMES = Set.of("http", "https", "mailto", "tel");

        @Override
        public JsonNode check(JsonNode value, String path, List<Violation> violations) {
            if (absent(value)) {
                return missing(this, path, violations);
            }
            String link = value.isString() ? value.stringValue().strip() : "";
            boolean internal = link.startsWith("/") && !link.startsWith("//") && !link.contains("\\");
            if (link.length() > 500 || !(internal || link.startsWith("#") || hasScheme(link, SCHEMES))) {
                violations.add(new Violation(path, "must be a page path (/stock), a web address, mailto: or tel:"));
                return null;
            }
            return NODES.stringNode(link);
        }
    }

    /** An http(s) image address: uploaded store media, or a public image. */
    record Image(String name, boolean required) implements FieldSpec {
        @Override
        public JsonNode check(JsonNode value, String path, List<Violation> violations) {
            if (absent(value)) {
                return missing(this, path, violations);
            }
            String url = value.isString() ? value.stringValue().strip() : "";
            if (url.length() > 500 || !hasScheme(url, Set.of("http", "https"))) {
                violations.add(new Violation(path, "must be an image address starting with https://"));
                return null;
            }
            return NODES.stringNode(url);
        }
    }

    record Color(String name, boolean required) implements FieldSpec {
        static final Pattern HEX = Pattern.compile("^#[0-9a-fA-F]{6}$");

        @Override
        public JsonNode check(JsonNode value, String path, List<Violation> violations) {
            if (absent(value)) {
                return missing(this, path, violations);
            }
            String color = value.isString() ? value.stringValue().strip() : "";
            if (!HEX.matcher(color).matches()) {
                violations.add(new Violation(path, "must be a colour like #1d4ed8"));
                return null;
            }
            return NODES.stringNode(color.toLowerCase(Locale.ROOT));
        }
    }

    record Choice(String name, boolean required, List<String> options) implements FieldSpec {
        @Override
        public JsonNode check(JsonNode value, String path, List<Violation> violations) {
            if (absent(value)) {
                return missing(this, path, violations);
            }
            if (!value.isString() || !options.contains(value.stringValue())) {
                violations.add(new Violation(path, "must be one of " + options));
                return null;
            }
            return value;
        }
    }

    record Number(String name, boolean required, double min, double max) implements FieldSpec {
        @Override
        public JsonNode check(JsonNode value, String path, List<Violation> violations) {
            if (value == null || value.isNull() || value.isMissingNode()) {
                return missing(this, path, violations);
            }
            if (!value.isNumber() || value.doubleValue() < min || value.doubleValue() > max) {
                violations.add(new Violation(path, "must be a number from " + format(min) + " to " + format(max)));
                return null;
            }
            return value.isIntegralNumber() ? NODES.numberNode(value.longValue()) : NODES.numberNode(value.doubleValue());
        }

        private static String format(double number) {
            return number == Math.rint(number) ? String.valueOf((long) number) : String.valueOf(number);
        }
    }

    record Bool(String name) implements FieldSpec {
        @Override
        public boolean required() {
            return false;
        }

        @Override
        public JsonNode check(JsonNode value, String path, List<Violation> violations) {
            if (value == null || value.isNull() || value.isMissingNode()) {
                return null;
            }
            if (!value.isBoolean()) {
                violations.add(new Violation(path, "must be true or false"));
                return null;
            }
            return value;
        }
    }

    /** A group of settings with fields of its own (a page's sign-in photo and text). */
    record Group(String name, List<FieldSpec> fields) implements FieldSpec {
        @Override
        public boolean required() {
            return false;
        }

        @Override
        public JsonNode check(JsonNode value, String path, List<Violation> violations) {
            if (value == null || value.isNull() || value.isMissingNode()) {
                return null;
            }
            if (!value.isObject()) {
                violations.add(new Violation(path, "must be an object"));
                return null;
            }
            return checkObject(fields, value, path, violations);
        }
    }

    /** A list of small objects (gallery images, FAQ entries), each with fields of its own. */
    record Items(String name, int maxItems, List<FieldSpec> fields) implements FieldSpec {
        @Override
        public boolean required() {
            return false;
        }

        @Override
        public JsonNode check(JsonNode value, String path, List<Violation> violations) {
            if (value == null || value.isNull() || value.isMissingNode()) {
                return null;
            }
            if (!value.isArray()) {
                violations.add(new Violation(path, "must be a list"));
                return null;
            }
            if (value.size() > maxItems) {
                violations.add(new Violation(path, "can have at most " + maxItems + " entries"));
                return null;
            }
            ArrayNode items = NODES.arrayNode();
            for (int i = 0; i < value.size(); i++) {
                JsonNode item = value.get(i);
                String itemPath = path + "[" + i + "]";
                if (!item.isObject()) {
                    violations.add(new Violation(itemPath, "must be an object"));
                    continue;
                }
                items.add(checkObject(fields, item, itemPath, violations));
            }
            return items;
        }
    }

    /** Checks an object against specs, keeping only the known, valid properties. */
    static ObjectNode checkObject(List<FieldSpec> fields, JsonNode object, String path, List<Violation> violations) {
        ObjectNode normalized = NODES.objectNode();
        for (FieldSpec field : fields) {
            JsonNode checked = field.check(object.get(field.name()), path + "." + field.name(), violations);
            if (checked != null) {
                normalized.set(field.name(), checked);
            }
        }
        return normalized;
    }

    private static boolean hasScheme(String url, Set<String> schemes) {
        try {
            URI uri = new URI(url);
            return uri.getScheme() != null && schemes.contains(uri.getScheme().toLowerCase(Locale.ROOT))
                    && (!uri.getScheme().startsWith("http") || uri.getHost() != null);
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
