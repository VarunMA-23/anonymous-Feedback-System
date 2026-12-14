
import java.util.*;

public class AnonymousFeedbackDemo {

    private static final Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {

        FeedbackRepository repository =
                new InMemoryFeedbackRepository();

        FeedbackService service =
                new FeedbackService(repository);

        while (true) {

            System.out.println("\n================================");
            System.out.println("   ANONYMOUS FEEDBACK SYSTEM");
            System.out.println("================================");
            System.out.println("1. Teacher");
            System.out.println("2. Student");
            System.out.println("3. Exit");
            System.out.print("Enter choice: ");

            int choice = readInt();

            switch (choice) {

                case 1:
                    teacherMenu(service);
                    break;

                case 2:
                    studentMenu(service);
                    break;

                case 3:
                    System.out.println("Thank you for using the system!");
                    return;

                default:
                    System.out.println("Invalid choice!");
            }
        }
    }

    // ================= TEACHER MENU =================

    private static void teacherMenu(FeedbackService service) {

        while (true) {

            System.out.println("\n===== TEACHER MENU =====");
            System.out.println("1. Create Feedback Form");
            System.out.println("2. View All Forms");
            System.out.println("3. View Feedback Responses");
            System.out.println("4. Back");
            System.out.print("Enter choice: ");

            int choice = readInt();

            switch (choice) {

                case 1:
                    createForm(service);
                    break;

                case 2:
                    viewForms(service);
                    break;

                case 3:
                    viewResponses(service);
                    break;

                case 4:
                    return;

                default:
                    System.out.println("Invalid choice!");
            }
        }
    }

    // ================= CREATE FORM =================

    private static void createForm(FeedbackService service) {

        System.out.print("\nEnter form title: ");
        String title = sc.nextLine();

        try {

            FeedbackForm form = service.createForm(title);

            System.out.println("\nForm created successfully!");
            System.out.println("Form ID: " + form.getId());

            while (true) {

                System.out.println("\nAdd Question:");
                System.out.println("1. Rating Question (1-5)");
                System.out.println("2. Text Question");
                System.out.println("3. Finish Form");
                System.out.print("Choice: ");

                int choice = readInt();

                if (choice == 3) {
                    break;
                }

                if (choice != 1 && choice != 2) {
                    System.out.println("Invalid choice!");
                    continue;
                }

                System.out.print("Enter question: ");
                String question = sc.nextLine();

                if (question.isBlank()) {
                    System.out.println("Question cannot be empty!");
                    continue;
                }

                if (choice == 1) {
                    service.addQuestion(
                            form.getId(),
                            new RatingQuestion(question)
                    );
                } else {
                    service.addQuestion(
                            form.getId(),
                            new TextQuestion(question)
                    );
                }

                System.out.println("Question added!");
            }

            if (form.getQuestions().isEmpty()) {
                System.out.println("Warning: This form has no questions.");
            }

        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // ================= VIEW FORMS =================

    private static void viewForms(FeedbackService service) {

        List<FeedbackForm> forms = service.getAllForms();

        System.out.println("\n===== AVAILABLE FORMS =====");

        if (forms.isEmpty()) {
            System.out.println("No forms available.");
            return;
        }

        for (FeedbackForm form : forms) {

            System.out.println("\nForm ID: " + form.getId());
            System.out.println("Title: " + form.getTitle());

            for (int i = 0; i < form.getQuestions().size(); i++) {

                System.out.println(
                        (i + 1) + ". " +
                        form.getQuestions().get(i).describe()
                );
            }
        }
    }

    // ================= STUDENT MENU =================

    private static void studentMenu(FeedbackService service) {

        List<FeedbackForm> forms = service.getAllForms();

        if (forms.isEmpty()) {
            System.out.println("\nNo feedback forms available!");
            return;
        }

        System.out.println("\n===== AVAILABLE FEEDBACK FORMS =====");

        for (FeedbackForm form : forms) {
            System.out.println(
                    form.getId() + ". " + form.getTitle()
            );
        }

        System.out.print("\nEnter Form ID: ");
        int formId = readInt();

        try {

            FeedbackForm form = service.getForm(formId);

            if (form.getQuestions().isEmpty()) {
                System.out.println("This form has no questions yet.");
                return;
            }

            System.out.println("\n===== " + form.getTitle() + " =====");
            System.out.println("Your responses are anonymous.");

            List<String> answers = new ArrayList<>();

            for (Question question : form.getQuestions()) {

                while (true) {

                    System.out.println("\n" + question.getText());

                    if (question instanceof RatingQuestion) {
                        System.out.println("Enter rating (1-5): ");
                    } else {
                        System.out.println("Enter your answer: ");
                    }

                    String answer = sc.nextLine();

                    try {
                        question.validate(answer);
                        answers.add(answer);
                        break;

                    } catch (IllegalArgumentException e) {
                        System.out.println(e.getMessage());
                        System.out.println("Please try again.");
                    }
                }
            }

            service.submitResponse(formId, answers);

            System.out.println("\nFeedback submitted successfully!");
            System.out.println("Thank you for your feedback.");

        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // ================= VIEW RESPONSES =================

    private static void viewResponses(FeedbackService service) {

        System.out.print("\nEnter Form ID: ");
        int formId = readInt();

        try {

            FeedbackForm form = service.getForm(formId);

            List<FeedbackResponse> responses =
                    service.getResponses(formId);

            System.out.println("\n===== FEEDBACK RESULTS =====");
            System.out.println("Form: " + form.getTitle());
            System.out.println("Total responses: " + responses.size());

            for (int i = 0; i < responses.size(); i++) {

                System.out.println("\nResponse " + (i + 1));

                List<String> answers =
                        responses.get(i).getAnswers();

                for (int j = 0; j < answers.size(); j++) {

                    System.out.println(
                            form.getQuestions().get(j).getText()
                            + ": " + answers.get(j)
                    );
                }
            }

            if (responses.isEmpty()) {
                System.out.println("No responses received yet.");
            }

        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // ================= INPUT VALIDATION =================

    private static int readInt() {

        while (true) {

            try {
                int value = Integer.parseInt(sc.nextLine().trim());
                return value;

            } catch (NumberFormatException e) {
                System.out.print("Enter a valid number: ");
            }
        }
    }
}

// ================= REPOSITORY INTERFACE =================

interface FeedbackRepository {

    int nextId();

    void saveForm(FeedbackForm form);

    Optional<FeedbackForm> findForm(int formId);

    List<FeedbackForm> findAllForms();

    void saveResponse(FeedbackResponse response);

    List<FeedbackResponse> findResponses(int formId);
}

// ================= REPOSITORY IMPLEMENTATION =================

class InMemoryFeedbackRepository implements FeedbackRepository {

    private final Map<Integer, FeedbackForm> forms =
            new HashMap<>();

    private final List<FeedbackResponse> responses =
            new ArrayList<>();

    private int counter = 0;

    public int nextId() {
        return ++counter;
    }

    public void saveForm(FeedbackForm form) {
        forms.put(form.getId(), form);
    }

    public Optional<FeedbackForm> findForm(int id) {
        return Optional.ofNullable(forms.get(id));
    }

    public List<FeedbackForm> findAllForms() {
        return new ArrayList<>(forms.values());
    }

    public void saveResponse(FeedbackResponse response) {
        responses.add(response);
    }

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

// ================= ABSTRACT QUESTION =================

abstract class Question {

    private final String text;

    protected Question(String text) {
        this.text = text;
    }

    public String getText() {
        return text;
    }

    public abstract void validate(String answer);

    protected abstract String getType();

    public String describe() {
        return text + " [" + getType() + "]";
    }
}

// ================= RATING QUESTION =================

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
            throw new IllegalArgumentException(
                    "Rating must be a number!"
            );
        }

        if (value < 1 || value > 5) {
            throw new IllegalArgumentException(
                    "Rating must be between 1 and 5!"
            );
        }
    }

    @Override
    protected String getType() {
        return "Rating 1-5";
    }
}

// ================= TEXT QUESTION =================

class TextQuestion extends Question {

    TextQuestion(String text) {
        super(text);
    }

    @Override
    public void validate(String answer) {

        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException(
                    "Answer cannot be empty!"
            );
        }
    }

    @Override
    protected String getType() {
        return "Free Text";
    }
}

// ================= FEEDBACK FORM =================

class FeedbackForm {

    private final int id;
    private final String title;

    private final List<Question> questions =
            new ArrayList<>();

    FeedbackForm(int id, String title) {

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException(
                    "Title is required!"
            );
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

    List<Question> getQuestions() {
        return Collections.unmodifiableList(questions);
    }
}

// ================= FEEDBACK RESPONSE =================

class FeedbackResponse {

    private final int formId;
    private final List<String> answers;

    FeedbackResponse(int formId, List<String> answers) {

        this.formId = formId;
        this.answers = List.copyOf(answers);
    }

    int getFormId() {
        return formId;
    }

    List<String> getAnswers() {
        return answers;
    }
}

// ================= SERVICE LAYER =================

class FeedbackService {

    private final FeedbackRepository repository;

    FeedbackService(FeedbackRepository repository) {
        this.repository = repository;
    }

    FeedbackForm createForm(String title) {

        FeedbackForm form =
                new FeedbackForm(repository.nextId(), title);

        repository.saveForm(form);

        return form;
    }

    void addQuestion(int formId, Question question) {

        FeedbackForm form = getForm(formId);

        form.addQuestion(question);

        repository.saveForm(form);
    }

    FeedbackForm getForm(int formId) {

        return repository.findForm(formId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "No form found with ID: " + formId
                        )
                );
    }

    List<FeedbackForm> getAllForms() {
        return repository.findAllForms();
    }

    FeedbackResponse submitResponse(
            int formId,
            List<String> answers) {

        FeedbackForm form = getForm(formId);

        List<Question> questions = form.getQuestions();

        if (answers.size() != questions.size()) {
            throw new IllegalArgumentException(
                    "Incorrect number of answers!"
            );
        }

        for (int i = 0; i < questions.size(); i++) {
            questions.get(i).validate(answers.get(i));
        }

        FeedbackResponse response =
                new FeedbackResponse(formId, answers);

        repository.saveResponse(response);

        return response;
    }

    List<FeedbackResponse> getResponses(int formId) {

        getForm(formId);

        return repository.findResponses(formId);
    }
}
