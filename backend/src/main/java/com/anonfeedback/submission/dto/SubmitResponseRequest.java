package com.anonfeedback.submission.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record SubmitResponseRequest(@NotNull List<@Valid AnswerInput> answers) {
}
