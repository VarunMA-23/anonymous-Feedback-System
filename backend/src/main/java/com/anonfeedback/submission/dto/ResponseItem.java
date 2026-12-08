package com.anonfeedback.submission.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ResponseItem(UUID id, Instant submittedAt, List<AnswerView> answers) {
}
