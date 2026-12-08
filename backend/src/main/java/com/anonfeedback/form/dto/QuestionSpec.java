package com.anonfeedback.form.dto;

import com.anonfeedback.form.question.Question;
import com.anonfeedback.form.question.QuestionType;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = TextSpec.class, name = "TEXT"),
        @JsonSubTypes.Type(value = RatingSpec.class, name = "RATING"),
        @JsonSubTypes.Type(value = ChoiceSpec.class, name = "CHOICE")
})
public sealed interface QuestionSpec permits TextSpec, RatingSpec, ChoiceSpec {

    QuestionType type();

    Question toQuestion(int position);
}
