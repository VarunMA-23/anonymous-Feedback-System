import { API_BASE } from "./config.js";

const BROWSER_KEY_STORAGE = "fb_browser_key";
const SLOW_NOTICE_MS = 4000;
const REQUEST_TIMEOUT_MS = 90000;
const IS_LOCAL_API = /^http:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/i.test(API_BASE);

export const SERVER_WAKE_MESSAGE =
    "Waking the server — this can take up to a minute on the free tier.";

export class ApiError extends Error {
    constructor(status, code, message, errors) {
        super(message);
        this.name = "ApiError";
        this.status = status;
        this.code = code;
        this.errors = errors ?? null;
    }

    get isNetworkError() {
        return this.status === 0;
    }
}

export function getBrowserKey() {
    try {
        const stored = window.localStorage.getItem(BROWSER_KEY_STORAGE);
        if (stored) {
            return stored;
        }
        const key = randomKey();
        window.localStorage.setItem(BROWSER_KEY_STORAGE, key);
        return key;
    } catch {
        return randomKey();
    }
}

export async function request(path, options = {}) {
    const { method = "GET", body, adminToken, browserKey, onServerWake } = options;

    const headers = { Accept: "application/json" };
    if (body !== undefined) {
        headers["Content-Type"] = "application/json";
    }
    if (adminToken) {
        headers["X-Admin-Token"] = adminToken;
    }
    if (browserKey) {
        headers["X-Browser-Key"] = browserKey;
    }

    const controller = new AbortController();
    const timeoutId = window.setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
    const slowId = onServerWake
        ? window.setTimeout(() => onServerWake(), SLOW_NOTICE_MS)
        : 0;

    let response;
    try {
        response = await fetch(API_BASE + path, {
            method,
            headers,
            body: body === undefined ? undefined : JSON.stringify(body),
            signal: controller.signal,
            credentials: "omit",
            cache: "no-store",
        });
    } catch (error) {
        window.clearTimeout(slowId);
        throw networkError(error && error.name === "AbortError");
    } finally {
        window.clearTimeout(timeoutId);
        window.clearTimeout(slowId);
    }

    const raw = await response.text();
    const payload = parseJson(raw);

    if (!response.ok) {
        throw problemDetailError(response.status, payload);
    }

    return payload;
}

function randomKey() {
    if (globalThis.crypto && typeof globalThis.crypto.randomUUID === "function") {
        return globalThis.crypto.randomUUID();
    }
    const bytes = globalThis.crypto.getRandomValues(new Uint8Array(16));
    return Array.from(bytes, (byte) => byte.toString(16).padStart(2, "0")).join("");
}

function parseJson(raw) {
    if (!raw) {
        return null;
    }
    try {
        return JSON.parse(raw);
    } catch {
        return null;
    }
}

function isObject(value) {
    return typeof value === "object" && value !== null;
}

function firstString(...values) {
    for (const value of values) {
        if (typeof value === "string" && value.trim() !== "") {
            return value;
        }
    }
    return "";
}

function networkError(timedOut) {
    const message = IS_LOCAL_API
        ? `Could not reach the API at ${API_BASE}. Start the backend (mvnw.cmd spring-boot:run) and try again.`
        : "The server did not answer. It may be waking up from sleep — this can take up to a minute. Try again in a moment.";
    return new ApiError(0, timedOut ? "REQUEST_TIMEOUT" : "NETWORK_ERROR", message, null);
}

function problemDetailError(status, payload) {
    const detail = isObject(payload) ? payload : {};
    const message = firstString(detail.detail, detail.title) || fallbackMessage(status);
    const code = typeof detail.code === "string" ? detail.code : fallbackCode(status);
    const errors = isObject(detail.errors) ? detail.errors : null;
    return new ApiError(status, code, message, errors);
}

function fallbackMessage(status) {
    switch (status) {
        case 400:
            return "The request was rejected. Check the details and try again.";
        case 401:
            return "This admin link is not valid.";
        case 404:
            return "That form could not be found.";
        case 409:
            return "That action conflicts with the form's current state.";
        case 413:
            return "The request was too large.";
        case 429:
            return "Too many requests. Wait a moment and try again.";
        default:
            return "The server returned an unexpected error. Try again.";
    }
}

function fallbackCode(status) {
    switch (status) {
        case 400:
            return "VALIDATION_FAILED";
        case 401:
            return "INVALID_ADMIN_TOKEN";
        case 404:
            return "FORM_NOT_FOUND";
        case 413:
            return "PAYLOAD_TOO_LARGE";
        case 429:
            return "RATE_LIMITED";
        default:
            return "INTERNAL_ERROR";
    }
}
