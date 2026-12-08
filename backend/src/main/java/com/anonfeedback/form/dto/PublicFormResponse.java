package com.anonfeedback.form.dto;

import java.util.List;

import com.anonfeedback.form.FormStatus;

public record PublicFormResponse(
        String slug,
        String title,
        String description,
        FormStatus status,
        boolean acceptingResponses,
        List<PublicQuestionView> questions) {
}
