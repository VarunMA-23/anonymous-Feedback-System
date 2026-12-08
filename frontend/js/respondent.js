import { ApiError, getBrowserKey, request, SERVER_WAKE_MESSAGE } from "./api.js";

const slug = (new URLSearchParams(location.search).get("f") ?? "").trim();

const pageTitle = document.querySelector("#page-title");
const pageDescription = document.querySelector("#page-description");
const loadingPanel = document.querySelector("#loading");
const loadingNote = document.querySelector("#loading-note");
const fatalPanel = document.querySelector("#fatal");
const fatalTitle = document.querySelector("#fatal-title");
const fatalMessage = document.querySelector("#fatal-message");
const fatalRetry = document.querySelector("#fatal-retry");
const formCard = document.querySelector("#form-card");
const closedNote = document.querySelector("#form-closed-note");
const responseForm = document.querySelector("#response-form");
const questionsHost = document.querySelector("#questions");
const submitButton = document.querySelector("#submit-response");
const statusRegion = document.querySelector("#submit-status");
const donePanel = document.querySelector("#done");

let rendered = [];
let submitting = false;
let acceptingResponses = false;
let submissionBlocked = false;
let uidCounter = 0;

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

function showWakeNote() {
    if (!loadingPanel.hidden) {
        loadingNote.textContent = SERVER_WAKE_MESSAGE;
        loadingNote.hidden = false;
    }
}

function showFatal(title, message, canRetry = false) {
    loadingPanel.hidden = true;
    formCard.hidden = true;
    donePanel.hidden = true;
    fatalTitle.textContent = title;
    fatalMessage.textContent = message;
    fatalRetry.hidden = !canRetry;
    fatalPanel.hidden = false;
}

/* ---------- rendering ---------- */

function renderQuestion(question, index) {
    const wrapper = el("div", "question");
    const fieldset = el("fieldset", "question-fieldset");
    const legend = el("legend", null, question.prompt);
    if (question.required) {
        legend.append(" ", el("span", "required-tag", "required"));
    }
    fieldset.append(legend);

    const markInvalid = (invalid) => {
        wrapper.classList.toggle("has-error", invalid);
        fieldset.querySelectorAll("input, textarea").forEach((input) => {
            if (invalid) {
                input.setAttribute("aria-invalid", "true");
            } else {
                input.removeAttribute("aria-invalid");
            }
        });
    };

    let read;
    let focus;

    if (question.type === "TEXT") {
        const maxLength = Number.isInteger(question.maxLength) ? question.maxLength : 1000;
        const id = uid("answer");
        const label = el("label", "visually-hidden", `Your answer to question ${index + 1}`);
        label.htmlFor = id;
        const textarea = document.createElement("textarea");
        textarea.id = id;
        textarea.rows = 4;
        textarea.maxLength = maxLength;
        textarea.placeholder = "Type your answer";
        if (question.required) {
            textarea.setAttribute("aria-required", "true");
        }
        const counter = el("p", "counter", `0 / ${maxLength} characters`);
        textarea.addEventListener("input", () => {
            counter.textContent = `${textarea.value.length} / ${maxLength} characters`;
        });
        fieldset.append(label, textarea, counter);
        read = () => (textarea.value.trim() === "" ? null : textarea.value.trim());
        focus = () => textarea.focus();
    } else if (question.type === "RATING") {
        const min = Number.isInteger(question.min) ? question.min : 1;
        const max = Number.isInteger(question.max) ? question.max : 5;
        const row = el("div", "rating-row");
        const name = uid("rating");
        for (let value = min; value <= max; value += 1) {
            const option = el("span", "scale-option");
            const input = document.createElement("input");
            input.type = "radio";
            input.name = name;
            input.id = uid("rating-option");
            input.value = String(value);
            if (question.required) {
                input.setAttribute("aria-required", "true");
            }
            const label = el("label", null, String(value));
            label.htmlFor = input.id;
            option.append(input, label);
            row.append(option);
        }
        fieldset.append(row, el("p", "help", `Scale ${min} to ${max}`));
        read = () => {
            const checked = row.querySelector("input:checked");
            return checked ? Number(checked.value) : null;
        };
        focus = () => {
            const first = row.querySelector("input");
            if (first) {
                first.focus();
            }
        };
    } else {
        const list = el("div", "choice-list");
        const name = uid("choice");
        const options = Array.isArray(question.options) ? question.options : [];
        options.forEach((optionValue) => {
            const row = el("div", "choice-option");
            const input = document.createElement("input");
            input.type = "radio";
            input.name = name;
            input.id = uid("choice-option");
            input.value = optionValue;
            if (question.required) {
                input.setAttribute("aria-required", "true");
            }
            const label = el("label", null, optionValue);
            label.htmlFor = input.id;
            row.append(input, label);
            list.append(row);
        });
        fieldset.append(list);
        read = () => {
            const checked = list.querySelector("input:checked");
            return checked ? checked.value : null;
        };
        focus = () => {
            const first = list.querySelector("input");
            if (first) {
                first.focus();
            }
        };
    }

    fieldset.addEventListener("input", () => markInvalid(false));
    wrapper.append(fieldset);

    return { wrapper, question, read, focus, markInvalid };
}

function renderForm(data) {
    acceptingResponses = Boolean(data.acceptingResponses);
    submissionBlocked = false;
    pageTitle.textContent = data.title;
    document.title = data.title;
    pageDescription.textContent = data.description ?? "";
    pageDescription.hidden = !data.description;

    closedNote.hidden = acceptingResponses;
    submitButton.disabled = !acceptingResponses;
    submitButton.textContent = acceptingResponses ? "Send response" : "Form closed";

    rendered = (data.questions ?? []).map((question, index) => renderQuestion(question, index));
    questionsHost.replaceChildren(...rendered.map((item) => item.wrapper));

    formCard.hidden = false;
    pageTitle.tabIndex = -1;
    pageTitle.focus();
}

/* ---------- submit ---------- */

function closeForm(message) {
    acceptingResponses = false;
    closedNote.textContent = message;
    closedNote.hidden = false;
    submitButton.disabled = true;
    submitButton.textContent = "Form closed";
}

function showDone() {
    formCard.hidden = true;
    donePanel.hidden = false;
    donePanel.focus();
    donePanel.scrollIntoView({ block: "center" });
}

function handleSubmitError(error) {
    if (!(error instanceof ApiError)) {
        setStatus("Something went wrong while sending your response. Try again.");
        return;
    }
    switch (error.code) {
        case "FORM_CLOSED":
            closeForm("This form was closed, so your response was not saved.");
            break;
        case "RESPONSE_LIMIT_REACHED":
            closeForm("This form has reached its response limit, so your response was not saved.");
            break;
        case "ALREADY_SUBMITTED":
            submissionBlocked = true;
            setStatus("You've already sent a response from this browser. Only one response per browser is allowed.");
            break;
        case "FORM_NOT_FOUND":
            setStatus("This form no longer exists, so the response could not be saved.");
            break;
        case "VALIDATION_FAILED": {
            const lines = error.errors
                ? Object.entries(error.errors).map(([field, detail]) => `${field}: ${String(detail)}`)
                : [];
            setStatus(error.message || "Some answers were rejected. Check them and try again.", lines);
            break;
        }
        default:
            setStatus(error.message || "We couldn't send your response. Try again.");
    }
}

async function handleSubmit(event) {
    event.preventDefault();
    if (submitting || !acceptingResponses) {
        return;
    }
    setStatus("");
    rendered.forEach((item) => item.markInvalid(false));

    const answers = [];
    const problems = [];

    rendered.forEach((item, index) => {
        const value = item.read();
        if (value === null) {
            if (item.question.required) {
                problems.push({
                    item,
                    message: `Question ${index + 1} needs an answer.`,
                });
            }
            return;
        }
        const limit = item.question.maxLength;
        if (item.question.type === "TEXT" && Number.isInteger(limit) && value.length > limit) {
            problems.push({
                item,
                message: `Question ${index + 1} is longer than ${limit} characters.`,
            });
            return;
        }
        answers.push({ questionId: item.question.id, value });
    });

    if (problems.length > 0) {
        problems.forEach(({ item }) => item.markInvalid(true));
        setStatus("Please fix these before sending:", problems.map(({ message }) => message));
        problems[0].item.focus();
        return;
    }

    submitting = true;
    submitButton.disabled = true;
    try {
        await request(`/api/forms/public/${encodeURIComponent(slug)}/responses`, {
            method: "POST",
            body: { answers },
            browserKey: getBrowserKey(),
            onServerWake: () => setStatus(SERVER_WAKE_MESSAGE),
        });
        showDone();
    } catch (error) {
        handleSubmitError(error);
    } finally {
        submitting = false;
        if (!formCard.hidden) {
            submitButton.disabled = !acceptingResponses || submissionBlocked;
        }
    }
}

/* ---------- load ---------- */

async function load() {
    fatalPanel.hidden = true;
    donePanel.hidden = true;
    formCard.hidden = true;
    loadingPanel.hidden = false;
    loadingNote.hidden = true;
    loadingNote.textContent = "";
    setStatus("");

    if (!slug) {
        showFatal(
            "This link is incomplete",
            "The public link looks like /form.html?f=abc123. Ask the creator to send the full link again.",
        );
        return;
    }

    try {
        const data = await request(`/api/forms/public/${encodeURIComponent(slug)}`, {
            onServerWake: showWakeNote,
        });
        loadingPanel.hidden = true;
        renderForm(data);
    } catch (error) {
        if (error instanceof ApiError && error.status === 404) {
            showFatal("Form not found", "This form doesn't exist, was removed, or the link has a typo.");
            return;
        }
        const message = error instanceof ApiError
            ? error.message
            : "Something went wrong while loading the form. Try again.";
        showFatal("Couldn't load the form", message, !(error instanceof ApiError) || error.status !== 404);
    }
}

responseForm.addEventListener("submit", handleSubmit);
fatalRetry.addEventListener("click", load);

load();
