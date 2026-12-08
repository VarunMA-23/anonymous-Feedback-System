package com.anonfeedback.submission;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.anonfeedback.common.ApiException;
import com.anonfeedback.common.ErrorCode;
import com.anonfeedback.common.PageResponse;
import com.anonfeedback.form.AdminAccess;
import com.anonfeedback.form.Form;
import com.anonfeedback.form.FormRepository;
import com.anonfeedback.form.question.Question;
import com.anonfeedback.submission.dto.AnswerInput;
import com.anonfeedback.submission.dto.AnswerView;
import com.anonfeedback.submission.dto.ResponseItem;
import com.anonfeedback.submission.dto.SubmitResponseRequest;
import com.anonfeedback.support.TokenHasher;
import com.fasterxml.jackson.databind.JsonNode;

@Service
public class ResponseServiceImpl implements ResponseService {

    private static final int MAX_PAGE_SIZE = 100;

    private final FormRepository formRepository;
    private final SubmissionRepository submissionRepository;
    private final AdminAccess adminAccess;
    private final Clock clock;

    public ResponseServiceImpl(FormRepository formRepository,
                               SubmissionRepository submissionRepository,
                               AdminAccess adminAccess,
                               Clock clock) {
        this.formRepository = formRepository;
        this.submissionRepository = submissionRepository;
        this.adminAccess = adminAccess;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void submit(String slug, String browserKey, SubmitResponseRequest request) {
        Form form = formRepository.findBySlugForUpdate(slug)
                .orElseThrow(() -> new ApiException(ErrorCode.FORM_NOT_FOUND, "Form not found"));
        if (!form.isAcceptingResponses()) {
            throw new ApiException(ErrorCode.FORM_CLOSED, "This form is closed");
        }
        if (browserKey == null || browserKey.isBlank()) {
            throw ApiException.validation("X-Browser-Key", "A browser key is required to submit");
        }
        String browserHash = TokenHasher.browserHash(form.getId(), browserKey.trim());
        if (submissionRepository.existsByFormIdAndBrowserHash(form.getId(), browserHash)) {
            throw new ApiException(ErrorCode.ALREADY_SUBMITTED,
                    "This browser has already submitted a response");
        }
        long responseCount = submissionRepository.countByFormId(form.getId());
        if (form.getMaxResponses() != null && responseCount >= form.getMaxResponses()) {
            throw new ApiException(ErrorCode.RESPONSE_LIMIT_REACHED,
                    "This form has reached its response limit");
        }

        Map<UUID, JsonNode> providedAnswers = collectAnswers(form, request.answers());
        Submission submission = Submission.create(form, browserHash, Instant.now(clock));
        for (Question question : form.getQuestions()) {
            Answer answer = question.createAnswer(providedAnswers.get(question.getId()));
            if (answer != null) {
                submission.addAnswer(answer);
            }
        }
        submissionRepository.save(submission);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ResponseItem> listResponses(String adminToken, int page, int size) {
        Form form = adminAccess.require(adminToken);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<Submission> submissions = submissionRepository.findByFormIdOrderBySubmittedAtDesc(
                form.getId(), PageRequest.of(safePage, safeSize));
        List<ResponseItem> items = submissions.getContent().stream()
                .map(this::toResponseItem)
                .toList();
        return new PageResponse<>(
                safePage,
                safeSize,
                submissions.getTotalElements(),
                submissions.getTotalPages(),
                items);
    }

    private Map<UUID, JsonNode> collectAnswers(Form form, List<AnswerInput> answers) {
        Set<UUID> knownQuestionIds = new HashSet<>();
        for (Question question : form.getQuestions()) {
            knownQuestionIds.add(question.getId());
        }
        Map<UUID, JsonNode> providedAnswers = new HashMap<>();
        for (AnswerInput input : answers) {
            if (input == null || input.questionId() == null) {
                throw ApiException.validation("answers", "Every answer needs a questionId");
            }
            if (!knownQuestionIds.contains(input.questionId())) {
                throw ApiException.validation("answers", "Unknown question: " + input.questionId());
            }
            if (providedAnswers.containsKey(input.questionId())) {
                throw ApiException.validation("answers",
                        "Duplicate answer for question: " + input.questionId());
            }
            providedAnswers.put(input.questionId(), input.value());
        }
        return providedAnswers;
    }

    private ResponseItem toResponseItem(Submission submission) {
        List<AnswerView> answers = submission.getAnswers().stream()
                .sorted(Comparator.comparingInt(answer -> answer.getQuestion().getPosition()))
                .map(answer -> new AnswerView(
                        answer.getQuestion().getId(),
                        answer.getQuestion().type().name(),
                        answer.getQuestion().getPrompt(),
                        answer.displayValue()))
                .toList();
        return new ResponseItem(submission.getId(), submission.getSubmittedAt(), answers);
    }
}
