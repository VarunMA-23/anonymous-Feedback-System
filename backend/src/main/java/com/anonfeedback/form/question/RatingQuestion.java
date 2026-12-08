package com.anonfeedback.form.question;

import com.anonfeedback.common.ApiException;
import com.anonfeedback.submission.Answer;
import com.anonfeedback.submission.RatingAnswer;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("RATING")
public class RatingQuestion extends Question {

    @Column(name = "min_rating")
    private int min;

    @Column(name = "max_rating")
    private int max;

    protected RatingQuestion() {
    }

    private RatingQuestion(String prompt, boolean required, int position, int min, int max) {
        super(prompt, required, position);
        validateRange(min, max);
        this.min = min;
        this.max = max;
    }

    public static RatingQuestion create(String prompt, boolean required, int position, int min, int max) {
        return new RatingQuestion(prompt, required, position, min, max);
    }

    @Override
    public QuestionType type() {
        return QuestionType.RATING;
    }

    @Override
    public Answer createAnswer(JsonNode rawValue) {
        if (isMissing(rawValue)) {
            requireAnswered(rawValue);
            return null;
        }
        if (!rawValue.isIntegralNumber() || !rawValue.canConvertToInt()) {
            throw invalidAnswer("a whole number is required");
        }
        int rating = rawValue.asInt();
        if (rating < min || rating > max) {
            throw invalidAnswer("the number must be between " + min + " and " + max);
        }
        return RatingAnswer.create(this, rating);
    }

    @Override
    public String describeExpectation() {
        return "a whole number between " + min + " and " + max;
    }

    public int getMin() {
        return min;
    }

    public int getMax() {
        return max;
    }

    private static void validateRange(int min, int max) {
        if (min < 1 || max > 10 || min >= max) {
            throw ApiException.validation("questions.rating",
                    "rating range must satisfy 1 <= min < max <= 10");
        }
    }
}
