package com.anonfeedback.form;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import com.anonfeedback.common.ApiException;
import com.anonfeedback.form.question.Question;
import com.anonfeedback.support.Ids;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "forms", uniqueConstraints = {
        @UniqueConstraint(name = "uk_forms_slug", columnNames = "slug"),
        @UniqueConstraint(name = "uk_forms_admin_token_hash", columnNames = "admin_token_hash")
})
public class Form {

    private static final Pattern SLUG_PATTERN = Pattern.compile("[A-Za-z0-9]{8}");

    @Id
    private UUID id;

    @Column(name = "admin_token_hash", nullable = false, length = 64)
    private String adminTokenHash;

    @Column(name = "slug", nullable = false, length = 8)
    private String slug;

    @Column(name = "title", nullable = false, length = 120)
    private String title;

    @Column(name = "description", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private FormStatus status;

    @Column(name = "max_responses")
    private Integer maxResponses;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @OneToMany(mappedBy = "form", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("position ASC")
    private List<Question> questions = new ArrayList<>();

    protected Form() {
    }

    public static Form create(String slug, String adminTokenHash, String title, String description,
                              Integer maxResponses, Instant createdAt) {
        Form form = new Form();
        form.id = Ids.newId();
        form.slug = requireSlug(slug);
        form.adminTokenHash = requireTokenHash(adminTokenHash);
        form.title = requireTitle(title);
        form.description = normalizeDescription(description);
        form.createdAt = requireCreatedAt(createdAt);
        form.status = FormStatus.OPEN;
        form.limitTo(maxResponses);
        return form;
    }

    public void addQuestion(Question question) {
        question.attachTo(this);
        questions.add(question);
    }

    public void close(Instant now) {
        if (status == FormStatus.CLOSED) {
            return;
        }
        status = FormStatus.CLOSED;
        closedAt = now;
    }

    public void reopen() {
        status = FormStatus.OPEN;
        closedAt = null;
    }

    public void limitTo(Integer newMaxResponses) {
        if (newMaxResponses != null && (newMaxResponses < 1 || newMaxResponses > 10_000)) {
            throw ApiException.validation("maxResponses", "maxResponses must be between 1 and 10000");
        }
        this.maxResponses = newMaxResponses;
    }

    public boolean isAcceptingResponses() {
        return status == FormStatus.OPEN;
    }

    public UUID getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public FormStatus getStatus() {
        return status;
    }

    public Integer getMaxResponses() {
        return maxResponses;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<Question> getQuestions() {
        return Collections.unmodifiableList(questions);
    }

    private static String requireSlug(String slug) {
        if (slug == null || !SLUG_PATTERN.matcher(slug).matches()) {
            throw new IllegalArgumentException("slug must be 8 alphanumeric characters");
        }
        return slug;
    }

    private static String requireTokenHash(String adminTokenHash) {
        if (adminTokenHash == null || adminTokenHash.length() != 64) {
            throw new IllegalArgumentException("adminTokenHash must be a SHA-256 hex digest");
        }
        return adminTokenHash;
    }

    private static String requireTitle(String rawTitle) {
        String value = rawTitle == null ? "" : rawTitle.trim();
        if (value.length() < 3 || value.length() > 120) {
            throw ApiException.validation("title", "title must be between 3 and 120 characters");
        }
        return value;
    }

    private static String normalizeDescription(String rawDescription) {
        if (rawDescription == null) {
            return null;
        }
        String value = rawDescription.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > 500) {
            throw ApiException.validation("description", "description must be at most 500 characters");
        }
        return value;
    }

    private static Instant requireCreatedAt(Instant createdAt) {
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt is required");
        }
        return createdAt;
    }
}
