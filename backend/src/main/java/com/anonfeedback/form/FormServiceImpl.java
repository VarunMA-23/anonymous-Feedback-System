package com.anonfeedback.form;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.anonfeedback.common.ApiException;
import com.anonfeedback.common.ErrorCode;
import com.anonfeedback.form.dto.AdminFormResponse;
import com.anonfeedback.form.dto.AdminQuestionView;
import com.anonfeedback.form.dto.CreateFormRequest;
import com.anonfeedback.form.dto.CreateFormResponse;
import com.anonfeedback.form.dto.PatchFormRequest;
import com.anonfeedback.form.dto.PublicFormResponse;
import com.anonfeedback.form.dto.PublicQuestionView;
import com.anonfeedback.form.dto.QuestionSpec;
import com.anonfeedback.form.question.ChoiceQuestion;
import com.anonfeedback.form.question.Question;
import com.anonfeedback.form.question.RatingQuestion;
import com.anonfeedback.form.question.TextQuestion;
import com.anonfeedback.submission.SubmissionRepository;
import com.anonfeedback.support.SlugGenerator;
import com.anonfeedback.support.TokenHasher;

@Service
public class FormServiceImpl implements FormService {

    private static final int MAX_SLUG_ATTEMPTS = 5;

    private final FormRepository formRepository;
    private final SubmissionRepository submissionRepository;
    private final AdminAccess adminAccess;
    private final Clock clock;

    public FormServiceImpl(FormRepository formRepository,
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
    public CreateFormResponse createForm(CreateFormRequest request) {
        String adminToken = TokenHasher.generateAdminToken();
        Form form = Form.create(
                allocateSlug(),
                TokenHasher.hash(adminToken),
                request.title(),
                request.description(),
                request.maxResponses(),
                Instant.now(clock));
        List<QuestionSpec> specs = request.questions();
        for (int position = 0; position < specs.size(); position++) {
            form.addQuestion(specs.get(position).toQuestion(position));
        }
        formRepository.save(form);
        return new CreateFormResponse(form.getSlug(), adminToken, form.getCreatedAt());
    }

    @Override
    @Transactional(readOnly = true)
    public PublicFormResponse getPublicForm(String slug) {
        Form form = formRepository.findBySlug(slug).orElseThrow(FormServiceImpl::formNotFound);
        List<PublicQuestionView> questions = form.getQuestions().stream()
                .map(this::toPublicQuestion)
                .toList();
        return new PublicFormResponse(
                form.getSlug(),
                form.getTitle(),
                form.getDescription(),
                form.getStatus(),
                form.isAcceptingResponses(),
                questions);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminFormResponse getAdminForm(String adminToken) {
        return toAdminForm(adminAccess.require(adminToken));
    }

    @Override
    @Transactional
    public AdminFormResponse updateAdminForm(String adminToken, PatchFormRequest request) {
        Form form = adminAccess.require(adminToken);
        if (request.getStatus() != null) {
            applyStatus(form, request.getStatus());
        }
        if (request.isMaxResponsesPresent()) {
            form.limitTo(request.getMaxResponses());
        }
        formRepository.save(form);
        return toAdminForm(form);
    }

    private void applyStatus(Form form, String requestedStatus) {
        FormStatus status;
        try {
            status = FormStatus.valueOf(requestedStatus.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw ApiException.validation("status", "status must be OPEN or CLOSED");
        }
        if (status == FormStatus.CLOSED) {
            form.close(Instant.now(clock));
        } else {
            form.reopen();
        }
    }

    private String allocateSlug() {
        for (int attempt = 0; attempt < MAX_SLUG_ATTEMPTS; attempt++) {
            String candidate = SlugGenerator.generate();
            if (!formRepository.existsBySlug(candidate)) {
                return candidate;
            }
        }
        throw new ApiException(ErrorCode.INTERNAL_ERROR, "Could not allocate a unique slug");
    }

    private AdminFormResponse toAdminForm(Form form) {
        long responseCount = submissionRepository.countByFormId(form.getId());
        List<AdminQuestionView> questions = form.getQuestions().stream()
                .map(question -> new AdminQuestionView(
                        question.getId(),
                        question.type().name(),
                        question.getPrompt(),
                        question.isRequired()))
                .toList();
        return new AdminFormResponse(
                form.getSlug(),
                form.getTitle(),
                form.getDescription(),
                form.getStatus(),
                form.getMaxResponses(),
                responseCount,
                form.getCreatedAt(),
                questions);
    }

    private PublicQuestionView toPublicQuestion(Question question) {
        Integer maxLength = null;
        Integer min = null;
        Integer max = null;
        List<String> options = null;
        switch (question.type()) {
            case TEXT -> maxLength = ((TextQuestion) question).getMaxLength();
            case RATING -> {
                RatingQuestion ratingQuestion = (RatingQuestion) question;
                min = ratingQuestion.getMin();
                max = ratingQuestion.getMax();
            }
            case CHOICE -> options = ((ChoiceQuestion) question).getOptions();
        }
        return new PublicQuestionView(
                question.getId(),
                question.type().name(),
                question.getPrompt(),
                question.isRequired(),
                maxLength,
                min,
                max,
                options);
    }

    private static ApiException formNotFound() {
        return new ApiException(ErrorCode.FORM_NOT_FOUND, "Form not found");
    }
}
