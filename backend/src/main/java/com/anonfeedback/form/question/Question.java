package com.anonfeedback.form.question;

import java.util.UUID;

import com.anonfeedback.common.ApiException;
import com.anonfeedback.form.Form;
import com.anonfeedback.submission.Answer;
import com.anonfeedback.support.Ids;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "questions", uniqueConstraints =
        @UniqueConstraint(name = "uk_questions_form_position", columnNames = {"form_id", "position"}))
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "qtype", discriminatorType = DiscriminatorType.STRING, length = 16)
public abstract class Question {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "form_id", nullable = false)
    private Form form;

    @Column(name = "prompt", nullable = false, length = 300)
    private String prompt;

    @Column(name = "required", nullable = false)
    private boolean required;

    @Column(name = "position", nullable = false)
    private int position;

    protected Question() {
    }

    protected Question(String prompt, boolean required, int position) {
        if (position < 0) {
            throw new IllegalArgumentException("position must not be negative");
        }
        this.id = Ids.newId();
        this.prompt = validatePrompt(prompt);
        this.required = required;
        this.position = position;
    }

    public abstract QuestionType type();

    public abstract Answer createAnswer(JsonNode rawValue);

    public abstract String describeExpectation();

    public void attachTo(Form form) {
        this.form = form;
    }

    protected boolean isMissing(JsonNode rawValue) {
        return rawValue == null
                || rawValue.isNull()
                || (rawValue.isTextual() && rawValue.asText().isBlank());
    }

    protected void requireAnswered(JsonNode rawValue) {
        if (required) {
            throw ApiException.validation("answers", "Answer required for question: " + prompt);
        }
    }

    protected ApiException invalidAnswer(String reason) {
        return ApiException.validation("answers",
                "Invalid answer for question '" + prompt + "': expected " + describeExpectation()
                        + " (" + reason + ")");
    }

    public UUID getId() {
        return id;
    }

    public String getPrompt() {
        return prompt;
    }

    public boolean isRequired() {
        return required;
    }

    public int getPosition() {
        return position;
    }

    private static String validatePrompt(String rawPrompt) {
        String value = rawPrompt == null ? "" : rawPrompt.trim();
        if (value.length() < 3 || value.length() > 300) {
            throw ApiException.validation("questions.prompt", "prompt must be between 3 and 300 characters");
        }
        return value;
    }
}
