import { ApiError, request, SERVER_WAKE_MESSAGE } from "./api.js";

const MIN_QUESTIONS = 1;
const MAX_QUESTIONS = 20;

const TYPE_LABELS = {
    TEXT: "Long text",
    RATING: "Rating scale",
    CHOICE: "Multiple choice",
};

const formElement = document.querySelector("#builder");
const titleInput = document.querySelector("#form-title");
const titleError = document.querySelector("#form-title-error");
const descriptionInput = document.querySelector("#form-description");
const descriptionError = document.querySelector("#form-description-error");
const maxResponsesInput = document.querySelector("#form-max-responses");
const maxResponsesError = document.querySelector("#form-max-responses-error");
const questionsHost = document.querySelector("#questions");
const addQuestionButton = document.querySelector("#add-question");
const questionCount = document.querySelector("#question-count");
const submitButton = document.querySelector("#create-form");
const statusRegion = document.querySelector("#builder-status");
const resultSection = document.querySelector("#result");
const resultTitle = document.querySelector("#result-title");
const resultStatus = document.querySelector("#result-status");
const publicLinkInput = document.querySelector("#public-link");
const adminLinkInput = document.querySelector("#admin-link");
const copyPublicButton = document.querySelector("#copy-public");
const copyAdminButton = document.querySelector("#copy-admin");

const cards = [];
let uidCounter = 0;
let submitting = false;

function uid(prefix) {
    uidCounter += 1;
    return `${prefix}-${uidCounter}`;
}

function el(tag, className, text) {
    const node = document.createElement(tag);
    if (className) {
        node.className = className;
    }
    if (text !== undefined && text !== null) {
        node.textContent = text;
    }
    return node;
}

function createButton(label, className, onClick) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = className;
    button.textContent = label;
    button.addEventListener("click", onClick);
    return button;
}

/* ---------- question cards ---------- */

function createQuestionCard(type = "TEXT") {
    const root = el("section", "question-card");
    const fieldset = el("fieldset", "question-fieldset");
    const legend = el("legend", "question-legend", "");
    fieldset.append(legend);

    const typeField = el("div", "field field-inline");
    const typeId = uid("question-type");
    const typeLabel = el("label", null, "Answer type");
    typeLabel.htmlFor = typeId;
    const typeSelect = document.createElement("select");
    typeSelect.id = typeId;
    for (const [value, label] of Object.entries(TYPE_LABELS)) {
        const option = document.createElement("option");
        option.value = value;
        option.textContent = label;
        typeSelect.append(option);
    }
    typeSelect.value = type;
    typeField.append(typeLabel, typeSelect);

    const requiredId = uid("question-required");
    const requiredField = el("div", "checkbox-field");
    const requiredInput = document.createElement("input");
    requiredInput.type = "checkbox";
    requiredInput.id = requiredId;
    requiredInput.checked = true;
    const requiredLabel = el("label", null, "Required");
    requiredLabel.htmlFor = requiredId;
    requiredField.append(requiredInput, requiredLabel);

    const card = {
        root,
        legend,
        typeSelect,
        required: requiredInput,
        body: el("div", "type-fields"),
        errorList: el("ul", "field-error-list"),
        prompt: null,
        fields: null,
        upButton: null,
        downButton: null,
        removeButton: null,
    };
    card.errorList.hidden = true;

    const actions = el("div", "question-actions");
    card.upButton = createButton("Move up", "button button-small button-secondary", () => moveCard(card, -1));
    card.downButton = createButton("Move down", "button button-small button-secondary", () => moveCard(card, 1));
    card.removeButton = createButton("Remove", "button button-small button-danger", () => removeCard(card));
    actions.append(card.upButton, card.downButton, card.removeButton);

    const toolbar = el("div", "question-toolbar");
    toolbar.append(typeField, requiredField, actions);
    fieldset.append(toolbar);

    const promptField = el("div", "field");
    const promptId = uid("question-prompt");
    const promptLabel = el("label", null, "Question");
    promptLabel.htmlFor = promptId;
    const promptInput = document.createElement("input");
    promptInput.type = "text";
    promptInput.id = promptId;
    promptInput.maxLength = 300;
    promptInput.autocomplete = "off";
    promptInput.placeholder = "What worked well?";
    card.prompt = promptInput;
    promptField.append(promptLabel, promptInput);
    fieldset.append(promptField, card.body, card.errorList);

    root.append(fieldset);
    typeSelect.addEventListener("change", () => {
        card.errorList.replaceChildren();
        card.errorList.hidden = true;
        renderTypeFields(card, typeSelect.value);
    });
    renderTypeFields(card, type);

    return card;
}

function numberField(container, labelText, options) {
    const id = uid("number");
    const field = el("div", "field field-narrow");
    const label = el("label", null, labelText);
    label.htmlFor = id;
    const input = document.createElement("input");
    input.type = "number";
    input.id = id;
    input.inputMode = "numeric";
    input.min = String(options.min);
    input.max = String(options.max);
    input.step = String(options.step ?? 1);
    if (options.value !== undefined) {
        input.value = String(options.value);
    }
    field.append(label, input);
    if (options.help) {
        field.append(el("p", "help", options.help));
    }
    container.append(field);
    return input;
}

function renderTypeFields(card, type) {
    card.body.replaceChildren();
    card.fields = {};

    if (type === "TEXT") {
        card.fields.maxLength = numberField(card.body, "Maximum characters", {
            min: 1,
            max: 2000,
            step: 1,
            value: 1000,
            help: "1–2 000 characters.",
        });
        return;
    }

    if (type === "RATING") {
        const row = el("div", "field-row");
        card.fields.min = numberField(row, "Lowest rating", { min: 1, max: 10, step: 1, value: 1 });
        card.fields.max = numberField(row, "Highest rating", { min: 1, max: 10, step: 1, value: 5 });
        card.body.append(row, el("p", "help", "Whole numbers from 1 to 10. The lowest must be below the highest."));
        return;
    }

    const field = el("div", "field");
    field.append(el("p", "field-label", "Options"));
    const list = el("div", "option-list");
    const optionInputs = [];
    card.fields.options = optionInputs;
    for (let index = 0; index < 3; index += 1) {
        addOptionRow(card, list, optionInputs);
    }
    card.fields.addOptionButton = createButton("Add option", "button button-small button-secondary", () => {
        if (optionInputs.length >= 10) {
            return;
        }
        addOptionRow(card, list, optionInputs);
    });
    field.append(list, card.fields.addOptionButton);
    field.append(el("p", "help", "2–10 distinct options, up to 120 characters each."));
    card.body.append(field);
    syncOptionLabels(card);
}

function addOptionRow(card, list, inputs) {
    const row = el("div", "option-row");
    const id = uid("option");
    const label = el("label", "option-label", "");
    label.htmlFor = id;
    const input = document.createElement("input");
    input.type = "text";
    input.id = id;
    input.maxLength = 120;
    input.autocomplete = "off";
    input.placeholder = "Option text";
    const removeButton = createButton("Remove", "button button-small button-secondary", () => {
        if (inputs.length <= 2) {
            return;
        }
        const index = inputs.indexOf(input);
        if (index === -1) {
            return;
        }
        inputs.splice(index, 1);
        row.remove();
        syncOptionLabels(card);
    });
    row.append(label, input, removeButton);
    list.append(row);
    inputs.push(input);
    syncOptionLabels(card);
    return input;
}

function syncOptionLabels(card) {
    if (!card.fields || !card.fields.options) {
        return;
    }
    const inputs = card.fields.options;
    inputs.forEach((input, index) => {
        const row = input.closest(".option-row");
        if (!row) {
            return;
        }
        const label = row.querySelector("label");
        const removeButton = row.querySelector("button");
        if (label) {
            label.textContent = `Option ${index + 1}`;
        }
        if (removeButton) {
            removeButton.disabled = inputs.length <= 2;
            removeButton.setAttribute("aria-label", `Remove option ${index + 1}`);
        }
    });
    if (card.fields.addOptionButton) {
        card.fields.addOptionButton.disabled = inputs.length >= 10;
    }
}

function syncCards() {
    cards.forEach((card, index) => {
        card.legend.textContent = `Question ${index + 1}`;
        card.upButton.disabled = index === 0;
        card.downButton.disabled = index === cards.length - 1;
        card.removeButton.disabled = cards.length <= MIN_QUESTIONS;
        card.removeButton.setAttribute("aria-label", `Remove question ${index + 1}`);
        card.upButton.setAttribute("aria-label", `Move question ${index + 1} up`);
        card.downButton.setAttribute("aria-label", `Move question ${index + 1} down`);
    });
    addQuestionButton.disabled = cards.length >= MAX_QUESTIONS;
    questionCount.textContent = `${cards.length} of ${MAX_QUESTIONS} questions`;
}

function addQuestion({ focus = true } = {}) {
    if (cards.length >= MAX_QUESTIONS) {
        return;
    }
    const card = createQuestionCard("TEXT");
    cards.push(card);
    questionsHost.append(card.root);
    syncCards();
    if (focus) {
        card.prompt.focus();
    }
}

function moveCard(card, delta) {
    const index = cards.indexOf(card);
    const target = index + delta;
    if (index === -1 || target < 0 || target >= cards.length) {
        return;
    }
    cards.splice(index, 1);
    cards.splice(target, 0, card);
    cards.forEach((item) => questionsHost.append(item.root));
    syncCards();
    const focusButton = delta < 0 ? card.upButton : card.downButton;
    if (!focusButton.disabled) {
        focusButton.focus();
    }
}

function removeCard(card) {
    if (cards.length <= MIN_QUESTIONS) {
        return;
    }
    const index = cards.indexOf(card);
    if (index === -1) {
        return;
    }
    cards.splice(index, 1);
    card.root.remove();
    syncCards();
    addQuestionButton.focus();
}

/* ---------- validation ---------- */

function setFieldError(input, errorElement, message) {
    input.setAttribute("aria-invalid", "true");
    errorElement.textContent = message;
}

function clearFieldError(input, errorElement) {
    input.removeAttribute("aria-invalid");
    errorElement.textContent = "";
}

function validateCard(card) {
    const messages = [];

    const prompt = card.prompt.value.trim();
    if (prompt.length < 3 || prompt.length > 300) {
        messages.push("Question text must be 3–300 characters.");
    }

    const type = card.typeSelect.value;
    if (type === "TEXT") {
        const raw = card.fields.maxLength.value.trim();
        const value = Number(raw);
        if (raw === "" || !Number.isInteger(value) || value < 1 || value > 2000) {
            messages.push("Maximum characters must be a whole number from 1 to 2 000.");
        }
    } else if (type === "RATING") {
        const minRaw = card.fields.min.value.trim();
        const maxRaw = card.fields.max.value.trim();
        const minValue = Number(minRaw);
        const maxValue = Number(maxRaw);
        if (minRaw === "" || !Number.isInteger(minValue) || minValue < 1 || minValue > 10) {
            messages.push("The lowest rating must be a whole number from 1 to 10.");
        }
        if (maxRaw === "" || !Number.isInteger(maxValue) || maxValue < 1 || maxValue > 10) {
            messages.push("The highest rating must be a whole number from 1 to 10.");
        }
        if (Number.isInteger(minValue) && Number.isInteger(maxValue) && minValue >= maxValue) {
            messages.push("The lowest rating must be below the highest rating.");
        }
    } else {
        const options = card.fields.options.map((input) => input.value.trim());
        if (options.length < 2 || options.length > 10) {
            messages.push("Add between 2 and 10 options.");
        }
        options.forEach((option, index) => {
            if (option.length < 1 || option.length > 120) {
                messages.push(`Option ${index + 1} must be 1–120 characters.`);
            }
        });
        const seen = new Set();
        options.forEach((option, index) => {
            if (option === "") {
                return;
            }
            if (seen.has(option)) {
                messages.push(`Option ${index + 1} is a duplicate.`);
            }
            seen.add(option);
        });
    }

    card.errorList.replaceChildren(...messages.map((message) => el("li", null, message)));
    card.errorList.hidden = messages.length === 0;
    return messages;
}

function buildPayload() {
    return {
        title: titleInput.value.trim(),
        description: descriptionInput.value.trim() || null,
        maxResponses: maxResponsesInput.value.trim() === "" ? null : Number(maxResponsesInput.value),
        questions: cards.map((card) => {
            const type = card.typeSelect.value;
            const base = {
                type,
                prompt: card.prompt.value.trim(),
                required: card.required.checked,
            };
            if (type === "TEXT") {
                return { ...base, maxLength: Number(card.fields.maxLength.value) };
            }
            if (type === "RATING") {
                return {
                    ...base,
                    min: Number(card.fields.min.value),
                    max: Number(card.fields.max.value),
                };
            }
            return { ...base, options: card.fields.options.map((input) => input.value.trim()) };
        }),
    };
}

function validateForm() {
    clearFieldError(titleInput, titleError);
    clearFieldError(descriptionInput, descriptionError);
    clearFieldError(maxResponsesInput, maxResponsesError);

    const problems = [];
    let firstInvalid = null;

    const title = titleInput.value.trim();
    if (title.length < 3 || title.length > 120) {
        setFieldError(titleInput, titleError, "The title must be 3–120 characters.");
        problems.push("The form title must be 3–120 characters.");
        firstInvalid = firstInvalid ?? titleInput;
    }

    if (descriptionInput.value.length > 500) {
        setFieldError(descriptionInput, descriptionError, "The description can be at most 500 characters.");
        problems.push("The description can be at most 500 characters.");
        firstInvalid = firstInvalid ?? descriptionInput;
    }

    const maxRaw = maxResponsesInput.value.trim();
    if (maxRaw !== "") {
        const maxValue = Number(maxRaw);
        if (!Number.isInteger(maxValue) || maxValue < 1 || maxValue > 10000) {
            setFieldError(
                maxResponsesInput,
                maxResponsesError,
                "The response limit must be a whole number from 1 to 10 000, or empty for no limit.",
            );
            problems.push("The response limit must be 1–10 000, or empty.");
            firstInvalid = firstInvalid ?? maxResponsesInput;
        }
    }

    if (cards.length < MIN_QUESTIONS) {
        problems.push("Add at least one question.");
    }

    cards.forEach((card, index) => {
        const messages = validateCard(card);
        messages.forEach((message) => problems.push(`Question ${index + 1}: ${message}`));
        if (messages.length > 0) {
            firstInvalid = firstInvalid ?? card.prompt;
        }
    });

    if (problems.length > 0) {
        setStatus("Please fix the following before creating the form:", problems);
        if (firstInvalid) {
            firstInvalid.focus();
        }
        return null;
    }

    return buildPayload();
}

/* ---------- status & result ---------- */

function setStatus(message, lines = []) {
    statusRegion.replaceChildren();
    if (!message) {
        return;
    }
    statusRegion.append(el("p", null, message));
    if (lines.length > 0) {
        const list = el("ul", "status-list");
        lines.forEach((line) => list.append(el("li", null, line)));
        statusRegion.append(list);
    }
}

function describeError(error) {
    if (!(error instanceof ApiError)) {
        return ["Something went wrong while creating the form. Try again.", []];
    }
    const message = error.message || "The server rejected the form.";
    const lines = error.errors
        ? Object.entries(error.errors).map(([field, detail]) => `${field}: ${String(detail)}`)
        : [];
    return [message, lines];
}

function setSubmitting(busy) {
    submitting = busy;
    submitButton.disabled = busy;
    submitButton.textContent = busy ? "Creating form…" : "Create form";
}

function showResult(created) {
    const publicUrl = new URL("form.html", location.href);
    publicUrl.searchParams.set("f", created.slug);
    const adminUrl = new URL("admin.html", location.href);
    adminUrl.hash = `token=${created.adminToken}`;

    publicLinkInput.value = publicUrl.href;
    adminLinkInput.value = adminUrl.href;
    resultStatus.textContent = "";
    formElement.hidden = true;
    resultSection.hidden = false;
    resultTitle.focus();
    resultSection.scrollIntoView({ block: "start" });
}

function wireCopy(button, input, name) {
    button.addEventListener("click", async () => {
        const text = input.value;
        if (!text) {
            return;
        }
        try {
            await navigator.clipboard.writeText(text);
        } catch {
            input.focus();
            input.select();
            resultStatus.textContent = `Automatic copy failed. The ${name.toLowerCase()} is selected — press Ctrl+C (or Cmd+C) to copy it.`;
            return;
        }
        resultStatus.textContent = `${name} copied to the clipboard.`;
        const original = button.textContent;
        button.textContent = "Copied";
        window.setTimeout(() => {
            button.textContent = original;
        }, 2000);
    });
}

/* ---------- submit ---------- */

async function handleSubmit(event) {
    event.preventDefault();
    if (submitting) {
        return;
    }
    setStatus("");
    resultSection.hidden = true;

    const payload = validateForm();
    if (!payload) {
        return;
    }

    setSubmitting(true);
    try {
        const created = await request("/api/forms", {
            method: "POST",
            body: payload,
            onServerWake: () => setStatus(SERVER_WAKE_MESSAGE),
        });
        showResult(created);
    } catch (error) {
        const [message, lines] = describeError(error);
        setStatus(message, lines);
    } finally {
        setSubmitting(false);
    }
}

/* ---------- init ---------- */

addQuestionButton.addEventListener("click", () => addQuestion());
formElement.addEventListener("submit", handleSubmit);
wireCopy(copyPublicButton, publicLinkInput, "Public link");
wireCopy(copyAdminButton, adminLinkInput, "Admin link");

addQuestion({ focus: false });
syncCards();
