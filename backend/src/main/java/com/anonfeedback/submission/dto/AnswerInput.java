package com.anonfeedback.submission.dto;

import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.NotNull;

public record AnswerInput(@NotNull UUID questionId, JsonNode value) {
}
