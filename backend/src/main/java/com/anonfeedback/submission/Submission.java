package com.anonfeedback.submission;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import com.anonfeedback.form.Form;
import com.anonfeedback.support.Ids;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "submissions",
        uniqueConstraints = @UniqueConstraint(name = "uk_submissions_form_browser",
                columnNames = {"form_id", "browser_hash"}),
        indexes = @Index(name = "idx_submissions_form_submitted", columnList = "form_id, submitted_at"))
public class Submission {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "form_id", nullable = false)
    private Form form;

    @Column(name = "browser_hash", nullable = false, length = 64)
    private String browserHash;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @OneToMany(mappedBy = "submission", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Answer> answers = new ArrayList<>();

    protected Submission() {
    }

    public static Submission create(Form form, String browserHash, Instant submittedAt) {
        if (form == null) {
            throw new IllegalArgumentException("form is required");
        }
        if (browserHash == null || browserHash.length() != 64) {
            throw new IllegalArgumentException("browserHash must be a SHA-256 hex digest");
        }
        if (submittedAt == null) {
            throw new IllegalArgumentException("submittedAt is required");
        }
        Submission submission = new Submission();
        submission.id = Ids.newId();
        submission.form = form;
        submission.browserHash = browserHash;
        submission.submittedAt = submittedAt;
        return submission;
    }

    public void addAnswer(Answer answer) {
        answer.attachTo(this);
        answers.add(answer);
    }

    public UUID getId() {
        return id;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public List<Answer> getAnswers() {
        return Collections.unmodifiableList(answers);
    }
}
