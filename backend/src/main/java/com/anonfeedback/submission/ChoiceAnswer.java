package com.anonfeedback.submission;

import com.anonfeedback.form.question.Question;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("CHOICE")
public class ChoiceAnswer extends Answer {

    @Column(name = "choice_value", length = 120)
    private String choice;

    protected ChoiceAnswer() {
    }

    private ChoiceAnswer(Question question, String choice) {
        super(question);
        this.choice = choice;
    }

    public static ChoiceAnswer create(Question question, String choice) {
        return new ChoiceAnswer(question, choice);
    }

    @Override
    public Object value() {
        return choice;
    }

    @Override
    public String displayValue() {
        return choice;
    }
}
