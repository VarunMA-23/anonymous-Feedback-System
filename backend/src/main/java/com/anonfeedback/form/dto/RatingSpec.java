package com.anonfeedback.form.dto;

import com.anonfeedback.form.question.Question;
import com.anonfeedback.form.question.QuestionType;
import com.anonfeedback.form.question.RatingQuestion;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RatingSpec(
        @NotBlank @Size(min = 3, max = 300) String prompt,
        boolean required,
        @Min(1) @Max(10) Integer min,
        @Min(1) @Max(10) Integer max) implements QuestionSpec {

    private static final int DEFAULT_MIN = 1;
    private static final int DEFAULT_MAX = 5;

    @Override
    public QuestionType type() {
        return QuestionType.RATING;
    }

    @Override
    public Question toQuestion(int position) {
        int lowerBound = min == null ? DEFAULT_MIN : min;
        int upperBound = max == null ? DEFAULT_MAX : max;
        return RatingQuestion.create(prompt, required, position, lowerBound, upperBound);
    }
}
