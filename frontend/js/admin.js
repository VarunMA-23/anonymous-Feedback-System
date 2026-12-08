import { ApiError, request, SERVER_WAKE_MESSAGE } from "./api.js";

const PAGE_SIZE = 20;
const TOKEN_STORAGE_KEY = "fb_admin_token";

const token = readToken();

const pageTitle = document.querySelector("#admin-title");
const pageDescription = document.querySelector("#admin-description");
const loadingPanel = document.querySelector("#loading");
const loadingNote = document.querySelector("#loading-note");
const fatalPanel = document.querySelector("#fatal");
const fatalTitle = document.querySelector("#fatal-title");
const fatalMessage = document.querySelector("#fatal-message");
const fatalRetry = document.querySelector("#fatal-retry");
const dashboard = document.querySelector("#dashboard");
const statusBadge = document.querySelector("#status-badge");
const responseCount = document.querySelector("#response-count");
const createdText = document.querySelector("#created-at");
const toggleButton = document.querySelector("#toggle-status");
const refreshButton = document.querySelector("#refresh");
const adminStatus = document.querySelector("#admin-status");
const responsesHost = document.querySelector("#responses");
const emptyState = document.querySelector("#responses-empty");
const pagination = document.querySelector("#pagination");
const prevButton = document.querySelector("#prev-page");
const nextButton = document.querySelector("#next-page");
const pageInfo = document.querySelector("#page-info");

let pageIndex = 0;
let totalPages = 0;
let currentStatus = "";
let busy = false;
let hasLoaded = false;

function readToken() {
    const hash = location.hash.replace(/^#/, "");
    let fromHash = "";
    if (hash) {
        fromHash = (new URLSearchParams(hash).get("token") ?? "").trim();
    }
    if (fromHash) {
        try {
            sessionStorage.setItem(TOKEN_STORAGE_KEY, fromHash);
        } catch {
            /* storage can be blocked; the in-memory token still works */
        }
        history.replaceState(null, "", location.pathname + location.search);
        return fromHash;
    }
    try {
        return (sessionStorage.getItem(TOKEN_STORAGE_KEY) ?? "").trim();
    } catch {
        return "";
    }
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

function formatDateTime(iso) {
    if (!iso) {
        return "—";
    }
    const date = new Date(iso);
    if (Number.isNaN(date.getTime())) {
        return "—";
    }
    return date.toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" });
}

function setStatus(message, lines = []) {
    adminStatus.replaceChildren();
    if (!message) {
        return;
    }
    adminStatus.append(el("p", null, message));
    if (lines.length > 0) {
        const list = el("ul", "status-list");
        lines.forEach((line) => list.append(el("li", null, line)));
        adminStatus.append(list);
    }
}

function setBusy(value) {
    busy = value;
    refreshButton.disabled = value;
    toggleButton.disabled = value || !currentStatus;
    prevButton.disabled = value || pageIndex <= 0;
    nextButton.disabled = value || pageIndex + 1 >= totalPages;
}

function showWakeNote() {
    if (!hasLoaded) {
        loadingNote.textContent = SERVER_WAKE_MESSAGE;
        loadingNote.hidden = false;
        return;
    }
    setStatus(SERVER_WAKE_MESSAGE);
}

function showFatal(title, message, canRetry = false) {
    loadingPanel.hidden = true;
    dashboard.hidden = true;
    fatalTitle.textContent = title;
    fatalMessage.textContent = message;
    fatalRetry.hidden = !canRetry;
    fatalPanel.hidden = false;
}

/* ---------- rendering ---------- */

function renderFormInfo(info) {
    currentStatus = info.status;
    document.title = `Admin · ${info.title}`;
    pageTitle.textContent = info.title;
    pageDescription.textContent = info.description ?? "";
    pageDescription.hidden = !info.description;

    statusBadge.textContent = info.status === "OPEN" ? "Open" : "Closed";
    statusBadge.classList.toggle("badge-open", info.status === "OPEN");
    statusBadge.classList.toggle("badge-closed", info.status !== "OPEN");

    const count = info.responseCount ?? 0;
    responseCount.textContent = info.maxResponses == null
        ? `${count} ${count === 1 ? "response" : "responses"} · no limit`
        : `${count} of ${info.maxResponses} responses`;

    createdText.textContent = formatDateTime(info.createdAt);
    toggleButton.textContent = info.status === "OPEN" ? "Close form" : "Reopen form";
    setBusy(busy);
}

function renderResponse(item) {
    const article = el("article", "card response");
    const meta = el("p", "response-meta");
    const time = document.createElement("time");
    time.dateTime = item.submittedAt ?? "";
    time.textContent = formatDateTime(item.submittedAt);
    meta.append(time);
    article.append(meta);

    const list = el("dl", "answer-list");
    const answers = Array.isArray(item.answers) ? item.answers : [];
    answers.forEach((answer) => {
        const row = el("div", "answer");
        const value = answer.displayValue == null ? "" : String(answer.displayValue);
        row.append(el("dt", null, answer.prompt), el("dd", null, value));
        list.append(row);
    });
    article.append(list);
    return article;
}

function renderResponses(page) {
    totalPages = page.totalPages ?? 0;
    if (Number.isInteger(page.page)) {
        pageIndex = page.page;
    }
    responsesHost.replaceChildren();

    const items = Array.isArray(page.items) ? page.items : [];
    if (items.length === 0) {
        emptyState.hidden = false;
        pagination.hidden = true;
        pageInfo.textContent = "";
        setBusy(busy);
        return;
    }

    emptyState.hidden = true;
    items.forEach((item) => responsesHost.append(renderResponse(item)));
    pagination.hidden = totalPages <= 1;
    pageInfo.textContent = `Page ${page.page + 1} of ${totalPages} · ${page.totalElements} total`;
    setBusy(busy);
}

/* ---------- loading ---------- */

async function loadResponses() {
    const page = await request(`/api/admin/responses?page=${pageIndex}&size=${PAGE_SIZE}`, {
        adminToken: token,
        onServerWake: showWakeNote,
    });
    const lastPage = Math.max((page.totalPages ?? 1) - 1, 0);
    if (pageIndex > lastPage) {
        pageIndex = lastPage;
        return loadResponses();
    }
    renderResponses(page);
}

async function loadDashboard() {
    setBusy(true);
    if (!hasLoaded) {
        dashboard.hidden = true;
        fatalPanel.hidden = true;
        loadingPanel.hidden = false;
        loadingNote.hidden = true;
        loadingNote.textContent = "";
    }
    try {
        const info = await request("/api/admin/form", {
            adminToken: token,
            onServerWake: showWakeNote,
        });
        renderFormInfo(info);
        await loadResponses();
        loadingPanel.hidden = true;
        dashboard.hidden = false;
        hasLoaded = true;
        setStatus("");
    } catch (error) {
        handleError(error);
    } finally {
        setBusy(false);
    }
}

function handleError(error) {
    if (error instanceof ApiError && error.status === 401) {
        showFatal(
            "That admin link isn't valid",
            "Check that you copied the whole link, including everything after the #. Admin links can't be recovered or reissued. Use the link you saved when the form was created.",
        );
        return;
    }
    if (!hasLoaded) {
        const message = error instanceof ApiError ? error.message : "Something went wrong. Try again.";
        showFatal("Couldn't load your form", message, true);
        return;
    }
    setStatus(error instanceof ApiError ? error.message : "Something went wrong. Try again.");
}

/* ---------- actions ---------- */

async function changePage(delta) {
    if (busy) {
        return;
    }
    const target = pageIndex + delta;
    if (target < 0 || (totalPages > 0 && target >= totalPages)) {
        return;
    }
    pageIndex = target;
    setBusy(true);
    setStatus("");
    try {
        await loadResponses();
    } catch (error) {
        handleError(error);
    } finally {
        setBusy(false);
    }
}

async function toggleStatus() {
    if (busy || !currentStatus) {
        return;
    }
    const next = currentStatus === "OPEN" ? "CLOSED" : "OPEN";
    setBusy(true);
    setStatus("");
    try {
        const info = await request("/api/admin/form", {
            method: "PATCH",
            body: { status: next },
            adminToken: token,
            onServerWake: showWakeNote,
        });
        renderFormInfo(info);
        setStatus(
            info.status === "OPEN"
                ? "The form is open and accepting responses."
                : "The form is closed. New submissions are blocked.",
        );
    } catch (error) {
        handleError(error);
    } finally {
        setBusy(false);
    }
}

refreshButton.addEventListener("click", () => {
    if (!busy) {
        loadDashboard();
    }
});
toggleButton.addEventListener("click", toggleStatus);
prevButton.addEventListener("click", () => changePage(-1));
nextButton.addEventListener("click", () => changePage(1));
fatalRetry.addEventListener("click", loadDashboard);

if (token) {
    loadDashboard();
} else {
    showFatal(
        "This page needs its admin link",
        "Open the admin link you saved when you created the form. It looks like /admin.html#token=… and is the only way to read responses.",
    );
}
