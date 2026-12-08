package com.anonfeedback.form.question;

import java.util.ArrayList;
import java.util.List;

import com.anonfeedback.common.ApiException;
import com.anonfeedback.submission.Answer;
import com.anonfeedback.submission.ChoiceAnswer;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;

@Entity
@DiscriminatorValue("CHOICE")
public class ChoiceQuestion extends Question {

    @ElementCollection
    @CollectionTable(name = "question_options", joinColumns = @JoinColumn(name = "question_id"))
    @OrderColumn(name = "option_index")
    @Column(name = "option_value", nullable = false, length = 120)
    private List<String> options = new ArrayList<>();

    protected ChoiceQuestion() {
    }

    private ChoiceQuestion(String prompt, boolean required, int position, List<String> options) {
        super(prompt, required, position);
        this.options = validateOptions(options);
    }

    public static ChoiceQuestion create(String prompt, boolean required, int position, List<String> options) {
        return new ChoiceQuestion(prompt, required, position, options);
    }

    @Override
    public QuestionType type() {
        return QuestionType.CHOICE;
    }

    @Override
    public Answer createAnswer(JsonNode rawValue) {
        if (isMissing(rawValue)) {
            requireAnswered(rawValue);
            return null;
        }
        if (!rawValue.isTextual()) {
            throw invalidAnswer("one of the listed options is required");
        }
        String choice = rawValue.asText();
        if (!options.contains(choice)) {
            throw invalidAnswer("the value is not one of the listed options");
        }
        return ChoiceAnswer.create(this, choice);
    }

    @Override
    public String describeExpectation() {
        return "one of: " + String.join(", ", options);
    }

    public List<String> getOptions() {
        return List.copyOf(options);
    }

    private static List<String> validateOptions(List<String> rawOptions) {
        if (rawOptions == null || rawOptions.size() < 2 || rawOptions.size() > 10) {
            throw ApiException.validation("questions.options", "options must contain between 2 and 10 entries");
        }
        List<String> cleaned = new ArrayList<>();
        for (String rawOption : rawOptions) {
            String option = rawOption == null ? "" : rawOption.trim();
            if (option.isEmpty() || option.length() > 120) {
                throw ApiException.validation("questions.options",
                        "each option must be between 1 and 120 characters");
            }
            if (cleaned.contains(option)) {
                throw ApiException.validation("questions.options", "options must be distinct");
            }
            cleaned.add(option);
        }
        return cleaned;
    }
}
