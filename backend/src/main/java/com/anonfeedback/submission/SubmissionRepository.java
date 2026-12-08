package com.anonfeedback.submission;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionRepository extends JpaRepository<Submission, UUID> {

    boolean existsByFormIdAndBrowserHash(UUID formId, String browserHash);

    long countByFormId(UUID formId);

    Page<Submission> findByFormIdOrderBySubmittedAtDesc(UUID formId, Pageable pageable);
}
