package com.anonfeedback.form.dto;

import java.util.UUID;

public record AdminQuestionView(UUID id, String type, String prompt, boolean required) {
}
