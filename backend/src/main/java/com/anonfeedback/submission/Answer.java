package com.anonfeedback.submission;

import java.util.UUID;

import com.anonfeedback.form.question.Question;
import com.anonfeedback.support.Ids;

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
@Table(name = "answers", uniqueConstraints =
        @UniqueConstraint(name = "uk_answers_submission_question", columnNames = {"submission_id", "question_id"}))
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "atype", discriminatorType = DiscriminatorType.STRING, length = 16)
public abstract class Answer {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false)
    private Submission submission;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    protected Answer() {
    }

    protected Answer(Question question) {
        this.id = Ids.newId();
        this.question = question;
    }

    void attachTo(Submission submission) {
        this.submission = submission;
    }

    public abstract Object value();

    public abstract String displayValue();

    public UUID getId() {
        return id;
    }

    public Question getQuestion() {
        return question;
    }
}
