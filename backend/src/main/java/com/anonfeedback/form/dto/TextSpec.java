package com.anonfeedback.form.dto;

import com.anonfeedback.form.question.Question;
import com.anonfeedback.form.question.QuestionType;
import com.anonfeedback.form.question.TextQuestion;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TextSpec(
        @NotBlank @Size(min = 3, max = 300) String prompt,
        boolean required,
        @Min(1) @Max(2000) Integer maxLength) implements QuestionSpec {

    private static final int DEFAULT_MAX_LENGTH = 1000;

    @Override
    public QuestionType type() {
        return QuestionType.TEXT;
    }

    @Override
    public Question toQuestion(int position) {
        int limit = maxLength == null ? DEFAULT_MAX_LENGTH : maxLength;
        return TextQuestion.create(prompt, required, position, limit);
    }
}
