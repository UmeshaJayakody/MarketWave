package com.marketwave.assistant.infrastructure.clients;

import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Reading the few fields the assistant needs, where a missing field is simply null. */
public final class Json {

    private Json() {
    }

    public static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asString();
    }

    public static Integer integer(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isNumber() ? value.asInt() : null;
    }

    public static Double number(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isNumber() ? value.asDouble() : null;
    }

    /** A whole amount reads as one ("21500000", not "2.15E+7", as a parsed double would give). */
    public static BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isNumber()) {
            return null;
        }
        BigDecimal amount = value.decimalValue();
        return amount.scale() < 0 ? amount.setScale(0) : amount;
    }

    /** The list itself, or its {@code items}. */
    public static List<JsonNode> items(JsonNode node) {
        JsonNode list = node.isArray() ? node : node.path("items");
        List<JsonNode> items = new ArrayList<>();
        list.forEach(items::add);
        return items;
    }

    public static List<String> strings(JsonNode node, String field) {
        List<String> values = new ArrayList<>();
        node.path(field).forEach(value -> values.add(value.asString()));
        return values;
    }
}
