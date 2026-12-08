package com.anonfeedback.form.question;

import com.anonfeedback.common.ApiException;
import com.anonfeedback.submission.Answer;
import com.anonfeedback.submission.TextAnswer;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("TEXT")
public class TextQuestion extends Question {

    @Column(name = "max_length")
    private int maxLength;

    protected TextQuestion() {
    }

    private TextQuestion(String prompt, boolean required, int position, int maxLength) {
        super(prompt, required, position);
        this.maxLength = validateMaxLength(maxLength);
    }

    public static TextQuestion create(String prompt, boolean required, int position, int maxLength) {
        return new TextQuestion(prompt, required, position, maxLength);
    }

    @Override
    public QuestionType type() {
        return QuestionType.TEXT;
    }

    @Override
    public Answer createAnswer(JsonNode rawValue) {
        if (isMissing(rawValue)) {
            requireAnswered(rawValue);
            return null;
        }
        if (!rawValue.isTextual()) {
            throw invalidAnswer("a text value is required");
        }
        String text = rawValue.asText();
        if (text.length() > maxLength) {
            throw invalidAnswer("answer is longer than " + maxLength + " characters");
        }
        return TextAnswer.create(this, text);
    }

    @Override
    public String describeExpectation() {
        return "text of at most " + maxLength + " characters";
    }

    public int getMaxLength() {
        return maxLength;
    }

    private static int validateMaxLength(int maxLength) {
        if (maxLength < 1 || maxLength > 2000) {
            throw ApiException.validation("questions.maxLength", "maxLength must be between 1 and 2000");
        }
        return maxLength;
    }
}
