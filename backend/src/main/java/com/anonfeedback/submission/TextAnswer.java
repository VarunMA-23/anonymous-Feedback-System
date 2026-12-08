package com.anonfeedback.submission;

import com.anonfeedback.form.question.Question;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("TEXT")
public class TextAnswer extends Answer {

    @Column(name = "text_value", length = 2000)
    private String text;

    protected TextAnswer() {
    }

    private TextAnswer(Question question, String text) {
        super(question);
        this.text = text;
    }

    public static TextAnswer create(Question question, String text) {
        return new TextAnswer(question, text);
    }

    @Override
    public Object value() {
        return text;
    }

    @Override
    public String displayValue() {
        return text;
    }
}
