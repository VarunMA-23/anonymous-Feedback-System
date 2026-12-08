package com.anonfeedback.submission.dto;

import java.util.UUID;

public record AnswerView(UUID questionId, String type, String prompt, String displayValue) {
}
