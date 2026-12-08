package com.anonfeedback.form.dto;

import java.time.Instant;
import java.util.List;

import com.anonfeedback.form.FormStatus;

public record AdminFormResponse(
        String slug,
        String title,
        String description,
        FormStatus status,
        Integer maxResponses,
        long responseCount,
        Instant createdAt,
        List<AdminQuestionView> questions) {
}
