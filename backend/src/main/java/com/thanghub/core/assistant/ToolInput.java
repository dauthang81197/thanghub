package com.thanghub.core.assistant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.thanghub.core.web.ApiProblem;
import java.util.UUID;

/** The arguments the model sent. All of it is untrusted until a service has checked it. */
public record ToolInput(ObjectNode json) {
    public boolean has(String name) {
        return json.hasNonNull(name);
    }

    /** The trimmed value, or null when absent or blank. */
    public String text(String name) {
        JsonNode value = json.get(name);
        if (value == null || value.isNull() || value.asText().isBlank()) {
            return null;
        }
        return value.asText().trim();
    }

    public String require(String name) {
        String value = text(name);
        if (value == null) {
            throw ApiProblem.badRequest(name, "Thiếu " + name);
        }
        return value;
    }

    /** Dong has no decimals: digits only, so "45.000" is refused instead of being read as 45. */
    public String dong(String name) {
        String value = require(name);
        if (!value.matches("[0-9]+")) {
            throw ApiProblem.badRequest(name, "Số tiền phải viết bằng chữ số, không dấu phân cách");
        }
        return value;
    }

    public UUID id(String name) {
        try {
            return UUID.fromString(require(name));
        } catch (IllegalArgumentException e) {
            throw ApiProblem.badRequest(name, "Mã không hợp lệ: " + name);
        }
    }

    /** Fixes a default now, so confirming tomorrow does what was shown today. */
    public void defaultTo(String name, String value) {
        if (text(name) == null) {
            json.put(name, value);
        }
    }
}
