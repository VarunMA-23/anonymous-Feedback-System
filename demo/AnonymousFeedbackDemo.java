import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/*
 * ANONYMOUS FEEDBACK - BASIC JAVA DEMO
 *
 * Run it (Java 11 or newer, nothing else to install):
 *     java AnonymousFeedbackDemo.java
 *
 * This file keeps only the core ideas behind a Java backend:
 *   Classes and objects     FeedbackForm, Question, FeedbackResponse
 *   Encapsulation           private fields, accessed only through methods
 *   Inheritance             RatingQuestion and TextQuestion extend Question
 *   Polymorphism            validate() behaves differently for each question type
 *   Abstraction             FeedbackRepository is an interface (a contract, not the how)
 *   Layers                  main -> FeedbackService -> FeedbackRepository
 *
 * Deliberately left out: security checks, shareable links, admin tokens, a real database.
 *
 * HOW THIS MAPS TO A SPRING BOOT PROJECT
 *   main()                              -> controller (HTTP requests replace these direct calls)
 *   FeedbackService                     -> a @Service class
 *   FeedbackRepository                  -> a Spring Data repository interface
 *   InMemoryFeedbackRepository          -> the database layer (H2 or PostgreSQL in the real app)
 *   FeedbackForm, FeedbackResponse      -> model classes that become database tables (@Entity)
 *   Constructor that receives the repo  -> dependency injection (Spring does this for you)
 */
public class AnonymousFeedbackDemo {

    public static void main(String[] args) {
        // Wiring: create each layer and hand it the layer it depends on.
        FeedbackRepository repository = new InMemoryFeedbackRepository();
        FeedbackService service = new FeedbackService(repository);

        // Teacher side: build a form.
        FeedbackForm form = service.createForm("Java Course Feedback");
        service.addQuestion(form.getId(), new RatingQuestion("How clear were the lectures?"));
        service.addQuestion(form.getId(), new RatingQuestion("How useful were the labs?"));
        service.addQuestion(form.getId(), new TextQuestion("Any suggestions?"));

        // Student side: submit anonymous answers.
        // No name, email or login is involved. A response only holds its answers.
        service.submitResponse(form.getId(), List.of("5", "4", "More live coding please"));
        service.submitResponse(form.getId(), List.of("4", "5", "Good pace"));

        // An invalid answer is rejected by the question objects themselves (polymorphism).
        try {
            service.submitResponse(form.getId(), List.of("9", "3", "Too many slides"));
        } catch (IllegalArgumentException e) {
            System.out.println("Rejected: " + e.getMessage());
        }

        // Teacher side: read the results.
        System.out.println("\n=== " + form.getTitle() + " ===");
        for (Question q : form.getQuestions()) {
            System.out.println("- " + q.describe());
        }

        List<FeedbackResponse> responses = service.getResponses(form.getId());
        System.out.println("\nResponses received: " + responses.size());
        for (int i = 0; i < responses.size(); i++) {
            System.out.println("Response " + (i + 1) + ": " + responses.get(i).getAnswers());
        }
    }
}

// ---------------------------------------------------------------------------
// ABSTRACTION: an interface says WHAT storage must do, not HOW it is done.
// ---------------------------------------------------------------------------
interface FeedbackRepository {
    int nextId();
    void saveForm(FeedbackForm form);
    Optional<FeedbackForm> findForm(int formId);
    void saveResponse(FeedbackResponse response);
    List<FeedbackResponse> findResponses(int formId);
}

// A concrete implementation of that contract. It stores data in memory,
// so the demo needs no database.
class InMemoryFeedbackRepository implements FeedbackRepository {
    private final Map<Integer, FeedbackForm> forms = new HashMap<>();
    private final List<FeedbackResponse> responses = new ArrayList<>();
    private int counter = 0;

    @Override
    public int nextId() {
        counter++;
        return counter;
    }

    @Override
    public void saveForm(FeedbackForm form) {
        forms.put(form.getId(), form);
    }

    @Override
    public Optional<FeedbackForm> findForm(int formId) {
        return Optional.ofNullable(forms.get(formId));
    }

    @Override
    public void saveResponse(FeedbackResponse response) {
        responses.add(response);
    }

    @Override
    public List<FeedbackResponse> findResponses(int formId) {
        List<FeedbackResponse> result = new ArrayList<>();
        for (FeedbackResponse r : responses) {
            if (r.getFormId() == formId) {
                result.add(r);
            }
        }
        return result;
    }
}

// ---------------------------------------------------------------------------
// INHERITANCE + POLYMORPHISM: Question is a base class. Each subclass
// decides its own validation rule, and the caller does not need to know which.
// ---------------------------------------------------------------------------
abstract class Question {
    private final String text; // encapsulated: read it through getText()

    protected Question(String text) {
        this.text = text;
    }

    public String getText() {
        return text;
    }

    // Every kind of question must define how it checks an answer.
    public abstract void validate(String answer);

    protected abstract String getType();

    public String describe() {
        return text + " [" + getType() + "]";
    }
}

class RatingQuestion extends Question {
    RatingQuestion(String text) {
        super(text);
    }

    @Override
    public void validate(String answer) {
        int value;
        try {
            value = Integer.parseInt(answer);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Rating must be a number, got: " + answer);
        }
        if (value < 1 || value > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5, got: " + value);
        }
    }

    @Override
    protected String getType() {
        return "rating 1-5";
    }
}

class TextQuestion extends Question {
    TextQuestion(String text) {
        super(text);
    }

    @Override
    public void validate(String answer) {
        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException("Text answer cannot be empty");
        }
    }

    @Override
    protected String getType() {
        return "free text";
    }
}

// ---------------------------------------------------------------------------
// ENCAPSULATION: fields are private. Outside code must use methods,
// so the form can protect its own rules (for example, a title is required).
// ---------------------------------------------------------------------------
class FeedbackForm {
    private final int id;
    private final String title;
    private final List<Question> questions = new ArrayList<>();

    FeedbackForm(int id, String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Title is required");
        }
        this.id = id;
        this.title = title;
    }

    int getId() {
        return id;
    }

    String getTitle() {
        return title;
    }

    void addQuestion(Question question) {
        questions.add(question);
    }

    // Read-only view: outside code cannot add or remove questions directly.
    List<Question> getQuestions() {
        return Collections.unmodifiableList(questions);
    }
}

// ---------------------------------------------------------------------------
// ANONYMITY BY DESIGN: there is no name, email or user id field here.
// A response knows only which form it belongs to and what was answered.
// ---------------------------------------------------------------------------
class FeedbackResponse {
    private final int formId;
    private final List<String> answers;

    FeedbackResponse(int formId, List<String> answers) {
        this.formId = formId;
        this.answers = List.copyOf(answers); // immutable copy
    }

    int getFormId() {
        return formId;
    }

    List<String> getAnswers() {
        return answers;
    }
}

// ---------------------------------------------------------------------------
// SERVICE LAYER: holds the business rules. It depends on the FeedbackRepository
// interface, not on a specific class, and receives it through the constructor.
// ---------------------------------------------------------------------------
class FeedbackService {
    private final FeedbackRepository repository;

    FeedbackService(FeedbackRepository repository) {
        this.repository = repository;
    }

    FeedbackForm createForm(String title) {
        FeedbackForm form = new FeedbackForm(repository.nextId(), title);
        repository.saveForm(form);
        return form;
    }

    void addQuestion(int formId, Question question) {
        FeedbackForm form = findFormOrThrow(formId);
        form.addQuestion(question);
        repository.saveForm(form);
    }

    FeedbackResponse submitResponse(int formId, List<String> answers) {
        FeedbackForm form = findFormOrThrow(formId);
        List<Question> questions = form.getQuestions();

        if (answers.size() != questions.size()) {
            throw new IllegalArgumentException("Expected " + questions.size() + " answers");
        }

        // Polymorphism: each question checks its own kind of answer.
        for (int i = 0; i < questions.size(); i++) {
            questions.get(i).validate(answers.get(i));
        }

        FeedbackResponse response = new FeedbackResponse(formId, answers);
        repository.saveResponse(response);
        return response;
    }

    List<FeedbackResponse> getResponses(int formId) {
        findFormOrThrow(formId);
        return repository.findResponses(formId);
    }

    private FeedbackForm findFormOrThrow(int formId) {
        return repository.findForm(formId)
                .orElseThrow(() -> new IllegalArgumentException("No form with id " + formId));
    }
}