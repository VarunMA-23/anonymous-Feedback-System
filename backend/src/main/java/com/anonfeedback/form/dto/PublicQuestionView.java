package com.anonfeedback.form.dto;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PublicQuestionView(
        UUID id,
        String type,
        String prompt,
        boolean required,
        Integer maxLength,
        Integer min,
        Integer max,
        List<String> options) {
}
