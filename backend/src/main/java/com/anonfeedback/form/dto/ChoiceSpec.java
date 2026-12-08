package com.anonfeedback.form.dto;

import java.util.List;

import com.anonfeedback.form.question.ChoiceQuestion;
import com.anonfeedback.form.question.Question;
import com.anonfeedback.form.question.QuestionType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChoiceSpec(
        @NotBlank @Size(min = 3, max = 300) String prompt,
        boolean required,
        @NotNull @Size(min = 2, max = 10) List<@Valid @NotBlank @Size(max = 120) String> options)
        implements QuestionSpec {

    @Override
    public QuestionType type() {
        return QuestionType.CHOICE;
    }

    @Override
    public Question toQuestion(int position) {
        return ChoiceQuestion.create(prompt, required, position, options);
    }
}
