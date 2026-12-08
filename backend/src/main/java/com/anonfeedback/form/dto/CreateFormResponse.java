package com.anonfeedback.form.dto;

import java.time.Instant;

public record CreateFormResponse(String slug, String adminToken, Instant createdAt) {
}
