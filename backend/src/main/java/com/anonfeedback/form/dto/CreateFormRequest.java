package com.anonfeedback.form.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record CreateFormRequest(
        @NotBlank @Size(min = 3, max = 120) String title,
        @Size(max = 500) String description,
        @Min(1) @Max(10_000) Integer maxResponses,
        @NotEmpty @Size(min = 1, max = 20) List<@Valid QuestionSpec> questions) {
}
