package com.anonfeedback;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class FeedbackFlowSmokeTest {

    private static final String CREATE_FORM_BODY = """
            {
              "title": "Feedback for my Saturday workshop",
              "description": "Two minutes, totally anonymous.",
              "maxResponses": 50,
              "questions": [
                {"type": "TEXT", "prompt": "What worked well?", "required": true, "maxLength": 1000},
                {"type": "RATING", "prompt": "Rate the session", "required": true, "min": 1, "max": 5},
                {"type": "CHOICE", "prompt": "Would you come again?", "required": false,
                 "options": ["Yes", "No", "Maybe"]}
              ]
            }
            """;

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate testRestTemplate;

    private RestTemplate rest;

    @BeforeEach
    void setUp() {
        rest = testRestTemplate.getRestTemplate();
        rest.setRequestFactory(new HttpComponentsClientHttpRequestFactory());
    }

    @Test
    void happyPathFromCreationToClosedForm() {
        JsonNode created = createForm();
        String slug = created.get("slug").asText();
        String adminToken = created.get("adminToken").asText();
        assertThat(slug).hasSize(8);
        assertThat(adminToken).hasSize(43);

        JsonNode publicForm = getJson("/api/forms/public/" + slug, null);
        assertThat(publicForm.get("acceptingResponses").asBoolean()).isTrue();
        JsonNode questions = publicForm.get("questions");
        assertThat(questions).hasSize(3);
        assertThat(questions.get(0).get("type").asText()).isEqualTo("TEXT");
        assertThat(questions.get(1).get("type").asText()).isEqualTo("RATING");
        assertThat(questions.get(2).get("options")).hasSize(3);

        String textQuestionId = questions.get(0).get("id").asText();
        String ratingQuestionId = questions.get(1).get("id").asText();
        String choiceQuestionId = questions.get(2).get("id").asText();

        Map<String, Object> submission = Map.of("answers", List.of(
                Map.of("questionId", textQuestionId, "value", "Great pacing, loved the demos."),
                Map.of("questionId", ratingQuestionId, "value", 5),
                Map.of("questionId", choiceQuestionId, "value", "Yes")));
        ResponseEntity<JsonNode> submitted =
                postJson("/api/forms/public/" + slug + "/responses", submission, "browser-smoke-1");
        assertThat(submitted.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        JsonNode adminForm = getJson("/api/admin/form", adminToken);
        assertThat(adminForm.get("responseCount").asLong()).isEqualTo(1);
        assertThat(adminForm.get("status").asText()).isEqualTo("OPEN");

        JsonNode responses = getJson("/api/admin/responses?page=0&size=20", adminToken);
        assertThat(responses.get("totalElements").asLong()).isEqualTo(1);
        JsonNode firstResponse = responses.get("items").get(0);
        Map<String, String> displayedAnswers = new HashMap<>();
        for (JsonNode answer : firstResponse.get("answers")) {
            displayedAnswers.put(answer.get("prompt").asText(), answer.get("displayValue").asText());
        }
        assertThat(displayedAnswers)
                .containsEntry("What worked well?", "Great pacing, loved the demos.")
                .containsEntry("Rate the session", "5")
                .containsEntry("Would you come again?", "Yes");

        JsonNode closed = patchJson("/api/admin/form", Map.of("status", "CLOSED"), adminToken).getBody();
        assertThat(closed.get("status").asText()).isEqualTo("CLOSED");

        ResponseEntity<JsonNode> rejected =
                postJson("/api/forms/public/" + slug + "/responses", submission, "browser-smoke-2");
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(rejected.getBody().get("code").asText()).isEqualTo("FORM_CLOSED");
    }

    @Test
    void secondSubmissionFromSameBrowserIsRejected() {
        JsonNode created = createForm();
        String slug = created.get("slug").asText();
        JsonNode publicForm = getJson("/api/forms/public/" + slug, null);
        String textQuestionId = publicForm.get("questions").get(0).get("id").asText();
        String ratingQuestionId = publicForm.get("questions").get(1).get("id").asText();
        Map<String, Object> submission = Map.of("answers", List.of(
                Map.of("questionId", textQuestionId, "value", "Solid session."),
                Map.of("questionId", ratingQuestionId, "value", 4)));

        assertThat(postJson("/api/forms/public/" + slug + "/responses", submission, "browser-duplicate")
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<JsonNode> duplicate =
                postJson("/api/forms/public/" + slug + "/responses", submission, "browser-duplicate");
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicate.getBody().get("code").asText()).isEqualTo("ALREADY_SUBMITTED");
    }

    @Test
    void missingRequiredAnswerIsRejected() {
        JsonNode created = createForm();
        String slug = created.get("slug").asText();
        JsonNode publicForm = getJson("/api/forms/public/" + slug, null);
        String choiceQuestionId = publicForm.get("questions").get(2).get("id").asText();
        Map<String, Object> submission = Map.of("answers", List.of(
                Map.of("questionId", choiceQuestionId, "value", "Yes")));

        ResponseEntity<JsonNode> rejected =
                postJson("/api/forms/public/" + slug + "/responses", submission, "browser-missing-required");
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(rejected.getBody().get("code").asText()).isEqualTo("VALIDATION_FAILED");
    }

    private JsonNode createForm() {
        ResponseEntity<JsonNode> response =
                postJson("/api/forms", CREATE_FORM_BODY, null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        return response.getBody();
    }

    private ResponseEntity<JsonNode> postJson(String path, Object body, String browserKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (browserKey != null) {
            headers.set("X-Browser-Key", browserKey);
        }
        return rest.exchange(url(path), HttpMethod.POST, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private ResponseEntity<JsonNode> patchJson(String path, Object body, String adminToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Admin-Token", adminToken);
        return rest.exchange(url(path), HttpMethod.PATCH, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private JsonNode getJson(String path, String adminToken) {
        HttpHeaders headers = new HttpHeaders();
        if (adminToken != null) {
            headers.set("X-Admin-Token", adminToken);
        }
        ResponseEntity<JsonNode> response =
                rest.exchange(url(path), HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        return response.getBody();
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}
