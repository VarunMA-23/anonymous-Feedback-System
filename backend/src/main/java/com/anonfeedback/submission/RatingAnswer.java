package com.anonfeedback.submission;

import com.anonfeedback.form.question.Question;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("RATING")
public class RatingAnswer extends Answer {

    @Column(name = "rating_value")
    private int rating;

    protected RatingAnswer() {
    }

    private RatingAnswer(Question question, int rating) {
        super(question);
        this.rating = rating;
    }

    public static RatingAnswer create(Question question, int rating) {
        return new RatingAnswer(question, rating);
    }

    @Override
    public Object value() {
        return rating;
    }

    @Override
    public String displayValue() {
        return Integer.toString(rating);
    }
}
