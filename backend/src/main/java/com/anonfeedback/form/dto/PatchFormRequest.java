package com.anonfeedback.form.dto;

import com.anonfeedback.common.ApiException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

public final class PatchFormRequest {

    private final String status;
    private final boolean maxResponsesPresent;
    private final Integer maxResponses;

    @JsonCreator
    public PatchFormRequest(@JsonProperty("status") String status,
                            @JsonProperty("maxResponses") JsonNode maxResponses) {
        this.status = status;
        this.maxResponsesPresent = maxResponses != null;
        this.maxResponses = parseMaxResponses(maxResponses);
    }

    public String getStatus() {
        return status;
    }

    public boolean isMaxResponsesPresent() {
        return maxResponsesPresent;
    }

    public Integer getMaxResponses() {
        return maxResponses;
    }

    private static Integer parseMaxResponses(JsonNode maxResponses) {
        if (maxResponses == null || maxResponses.isNull()) {
            return null;
        }
        if (!maxResponses.isIntegralNumber() || !maxResponses.canConvertToInt()) {
            throw ApiException.validation("maxResponses", "maxResponses must be a whole number or null");
        }
        return maxResponses.asInt();
    }
}
