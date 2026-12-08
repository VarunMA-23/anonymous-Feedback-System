# CLAUDE.md — Anonymous Feedback System (`anon-feedback`)

## 1. What this project is

A single-form anonymous feedback tool:

1. A **creator** opens the site, builds a form (N questions), and gets two links:
   - a **public link** (`/form.html?f=<slug>`) to share,
   - a **secret admin link** (`/admin.html#token=<token>`) to read responses.
2. **Respondents** open the public link, answer anonymously, and submit. No account, no name, no email.
3. The creator opens the admin link to see all responses, newest first, and can close/reopen the link.

That is the entire product. Anything not listed in §3 is out of scope.

**Hard constraint:** the backend is 100% Java (Spring Boot). The frontend is plain HTML/CSS/vanilla JS with no build step and no framework. There is no Node/Python code anywhere in the request path.

---

## 2. Tech stack (locked)

| Layer | Choice |
|---|---|
| Language / JDK | Java 21 (`C:\Program Files\Java\jdk-21` on this machine) |
| Backend | Spring Boot 3.x (Web, Data JPA, Validation, Actuator) |
| Build | Maven (`pom.xml` + Maven Wrapper) |
| DB (prod) | PostgreSQL on Render |
| DB (local) | H2 in-memory — **no Docker, no local Postgres install** |
| DB (tests) | H2 in-memory |
| Schema | JPA `ddl-auto`: `update` in prod, `create-drop` locally/tests. No Flyway, no `.sql` files |
| Frontend | Static HTML + CSS + ES modules, deployed on Vercel |
| Backend hosting | Render free web service, built from one small `Dockerfile` |
| Tests | JUnit 5 smoke tests only (§11) |

**Simplicity mode (important):**

- The `Dockerfile` exists for exactly one reason: **Render has no native Java runtime**, so Java must arrive as a container image. It is infra, not app code. You **never install Docker locally** and never run `docker build`; Render builds the image in the cloud from the repo. Write the file once, never touch it again.
- Simplest local loop = `.\mvnw.cmd spring-boot:run` against H2. Nothing else to install or start.

**Do not add:** Docker Desktop, docker-compose, Flyway/Liquibase, Lombok, MapStruct, React/Vue/TypeScript, Node build tooling, Spring Security, OAuth, Redis, queues, Kafka, GraphQL, microservices, JS serverless functions.

---

## 3. Scope (v1)

**In scope**

- Create a form: title, optional description, optional max-response cap, 1–20 questions.
- Question types: `TEXT` (long answer), `RATING` (integer scale, default 1–5), `CHOICE` (single select from 2–10 options).
- Public form page → submit one response per browser.
- Admin page: list responses (paginated), toggle form `OPEN`/`CLOSED`.
- Duplicate-submit guard and optional response cap.

**Explicitly out of scope** (do not build, do not stub): creator accounts/passwords, email or notifications, editing questions after creation, multiple forms per creator, CSV export, stats/averages, QR codes, response deletion, file uploads, CAPTCHA, image/emoji reactions, i18n, dark-mode toggle.

---

## 4. Repository layout

```
Java project/                      # repo root (run `git init` here; it is currently empty)
├── CLAUDE.md
├── .gitignore                     # target/, .env, .idea/, *.iml, .DS_Store, node_modules/
├── backend/
│   ├── pom.xml
│   ├── mvnw  mvnw.cmd  .mvn/wrapper/…
│   ├── Dockerfile                 # used ONLY by Render
│   └── src/
│       ├── main/java/com/anonfeedback/
│       │   ├── AnonFeedbackApplication.java
│       │   ├── config/            # CorsConfig, ClockConfig
│       │   ├── common/            # ApiException, ErrorCode, GlobalExceptionHandler, PageResponse
│       │   ├── form/              # entity + service + controller + dto
│       │   │   ├── question/      # Question hierarchy
│       │   │   └── dto/           # CreateFormRequest, QuestionSpec hierarchy, responses
│       │   ├── submission/        # Submission, Answer hierarchy, service, controller, dto
│       │   └── support/           # TokenHasher, SlugGenerator, Ids
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── application-local.yml
│       └── test/
│           ├── java/com/anonfeedback/AnonFeedbackApplicationTests.java
│           ├── java/com/anonfeedback/FeedbackFlowSmokeTest.java
│           └── resources/application-test.yml
└── frontend/
    ├── index.html                 # form builder
    ├── form.html                  # respondent view
    ├── admin.html                 # creator dashboard
    ├── css/styles.css
    ├── js/config.js  api.js  builder.js  respondent.js  admin.js
    └── vercel.json
```

Package-by-feature (`form`, `submission`), not by layer (`controllers/`, `services/`).
Total: one Dockerfile, one `pom.xml`, two app config files, one test config file. Nothing else.

---

## 5. Domain model

### 5.1 Entities

```java
Form          id(UUID) adminTokenHash(String, unique) slug(String, unique)
              title(String) description(String) status(FormStatus) maxResponses(Integer, null=unlimited)
              createdAt(Instant) closedAt(Instant, null)
              questions(List<Question>)          // orphanRemoval, ordered by position

Question      id(UUID) form(Form) prompt(String) required(boolean) position(int)
              @Inheritance(SINGLE_TABLE) @DiscriminatorColumn("qtype")
   ├── TextQuestion    maxLength(int)
   ├── RatingQuestion  min(int) max(int)
   └── ChoiceQuestion  options(List<String>)   // @ElementCollection, ordered

Submission    id(UUID) form(Form) browserHash(String) submittedAt(Instant)
              UNIQUE (form_id, browser_hash)
              answers(List<Answer>)

Answer        id(UUID) submission(Submission) question(Question)
              @Inheritance(SINGLE_TABLE) @DiscriminatorColumn("atype")
   ├── TextAnswer    text(String)
   ├── RatingAnswer  rating(int)
   └── ChoiceAnswer  choice(String)
```

- No `User` / `Creator` table. The form *is* the creator's identity. Nothing about the person who created it is stored.
- **Questions are immutable after creation.** Only `title`, `description`, `status`, `maxResponses` change. This keeps stored answers consistent and removes a whole class of bugs.
- IDs are UUID v4 generated in Java. Timestamps are `Instant`, stored/returned in UTC, rendered in local time by the frontend.

### 5.2 Database schema (generated by JPA)

No migration files. Hibernate creates/updates the tables from the entities above. Expected physical tables (default naming strategy converts camelCase → snake_case):

| Table | Notes |
|---|---|
| `forms` | `admin_token_hash` unique, `slug` unique, `status` varchar |
| `questions` | single table + `qtype` discriminator; `(form_id, position)` unique |
| `question_options` | element collection for `ChoiceQuestion.options`, ordered by index |
| `submissions` | `(form_id, browser_hash)` unique; index on `(form_id, submitted_at desc)` |
| `answers` | single table + `atype` discriminator; `(submission_id, question_id)` unique |

- `application-local.yml` / tests: `ddl-auto: create-drop` (fresh schema every boot; local data is disposable).
- `application-prod.yml`: `ddl-auto: update` (Render Postgres persists across deploys).
- Never `create-drop` in prod. Add `@Index`/`@UniqueConstraint` annotations on the entities instead of hand-writing DDL.
- `open-in-view: false`; lazy collections are fetched inside `@Transactional` service methods, never in controllers.

---

## 6. OOP requirements (the graded part)

The project must *show* the four fundamentals in real code, not in comments. No named GoF patterns, no speculative abstractions. Exactly these, and nothing more:

1. **Encapsulation**
   - Every entity has `private` fields, a `protected` no-arg constructor for JPA, and a `static` factory (`Form.create(...)`, `Submission.create(...)`) that validates its inputs.
   - No public setters for invariants. State changes go through intention-revealing methods: `form.close()`, `form.reopen()`, `form.limitTo(int)`.
   - `TokenHasher`, `SlugGenerator` are small final utility classes with private constructors; hashing/`SecureRandom` logic never leaks into services or controllers.
2. **Inheritance**
   - `Question` is an `abstract class`; `TextQuestion`, `RatingQuestion`, `ChoiceQuestion` extend it.
   - `Answer` is an `abstract class`; `TextAnswer`, `RatingAnswer`, `ChoiceAnswer` extend it.
   - Shared rules live in the base class (required-answer check, prompt length); type-specific rules live in overrides.
3. **Polymorphism**
   - `Question` declares `abstract QuestionType type()`, `abstract Answer createAnswer(JsonNode raw)`, `abstract String describeExpectation()`.
   - The submit service loops over questions and calls `question.createAnswer(raw)` — it never `instanceof`-switches. Validation throws from the subclass, so a new question type is a new class, not a new `if`.
   - `Answer` declares `abstract Object value()` and `abstract String displayValue()`; the read API calls `displayValue()` for every answer.
4. **Abstraction / interfaces**
   - `FormService` and `ResponseService` are interfaces; `FormServiceImpl` / `ResponseServiceImpl` are the implementations (constructor injection, `@Service`).
   - Controllers depend on the interface, never the implementation.
   - DTOs are Java 21 `record`s; the request question payload is a `sealed interface QuestionSpec permits TextSpec, RatingSpec, ChoiceSpec`.

If a class does not need to be abstract, an interface, or a record, do not make it so. Three clear examples you can point at in a viva beat ten decorative ones.

---

## 7. HTTP API

Base URL: `${API_BASE}` — `http://localhost:8080` locally, the Render URL in production.
All JSON, UTF-8, UTC ISO-8601 timestamps. Errors use RFC 7807 `ProblemDetail` with an extra `code` field.

### 7.1 Public (no auth)

**`POST /api/forms`** — create a form

```json
{
  "title": "Feedback for my Saturday workshop",
  "description": "Two minutes, totally anonymous.",
  "maxResponses": 50,
  "questions": [
    { "type": "TEXT",   "prompt": "What worked well?",    "required": true,  "maxLength": 1000 },
    { "type": "RATING", "prompt": "Rate the session",     "required": true,  "min": 1, "max": 5 },
    { "type": "CHOICE", "prompt": "Would you come again?", "required": false, "options": ["Yes", "No", "Maybe"] }
  ]
}
```

`201` →
```json
{ "slug": "k7Qm2xRt", "adminToken": "mJ8...43chars", "createdAt": "2026-12-08T09:14:02Z" }
```

- `adminToken` is returned **exactly once** and is never recoverable. The UI must tell the user to save the admin link.
- The server returns only `slug` + `adminToken`; URL construction is the frontend's job (`/form.html?f=<slug>`, `/admin.html#token=<adminToken>`).

**`GET /api/forms/public/{slug}`** — respondent reads the form

```json
{
  "slug": "k7Qm2xRt",
  "title": "Feedback for my Saturday workshop",
  "description": "Two minutes, totally anonymous.",
  "status": "OPEN",
  "acceptingResponses": true,
  "questions": [
    { "id": "…uuid…", "type": "TEXT",   "prompt": "What worked well?", "required": true, "maxLength": 1000 },
    { "id": "…uuid…", "type": "RATING", "prompt": "Rate the session",  "required": true, "min": 1, "max": 5 },
    { "id": "…uuid…", "type": "CHOICE", "prompt": "Would you come again?", "required": false,
      "options": ["Yes", "No", "Maybe"] }
  ]
}
```

Never expose the admin token hash, response count, or form id here. `404 NOT_FOUND` for unknown/closed-to-the-world slugs.

**`POST /api/forms/public/{slug}/responses`** — submit

```json
{ "answers": [
    { "questionId": "…uuid…", "value": "Great pacing, loved the demos." },
    { "questionId": "…uuid…", "value": 5 },
    { "questionId": "…uuid…", "value": "Yes" }
] }
```

Header `X-Browser-Key: <opaque-random-string>` (see §8.3). `201` with empty body.

### 7.2 Admin (header `X-Admin-Token: <token>` required)

**`GET /api/admin/form`**
```json
{ "slug": "k7Qm2xRt", "title": "…", "description": "…", "status": "OPEN",
  "maxResponses": 50, "responseCount": 12, "createdAt": "…",
  "questions": [ { "id": "…", "type": "TEXT", "prompt": "…", "required": true } ] }
```

**`PATCH /api/admin/form`** — partial update, both fields optional
```json
{ "status": "CLOSED", "maxResponses": null }
```
Returns the same body as `GET /api/admin/form`. Reopening sets `closedAt = null`.

**`GET /api/admin/responses?page=0&size=20`**
```json
{
  "page": 0, "size": 20, "totalElements": 12, "totalPages": 1,
  "items": [
    { "id": "…", "submittedAt": "2026-12-08T10:02:11Z",
      "answers": [
        { "questionId": "…", "type": "TEXT",   "prompt": "What worked well?", "displayValue": "Great pacing…" },
        { "questionId": "…", "type": "RATING", "prompt": "Rate the session",  "displayValue": "5" },
        { "questionId": "…", "type": "CHOICE", "prompt": "Would you come again?", "displayValue": "Yes" }
      ] }
  ]
}
```

Ordering is always `submittedAt DESC`. Clamp `size` to 1–100, default 20, page ≥ 0.

### 7.3 Status codes & error codes

| HTTP | `code` | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Bean/domain validation; include `errors: {field: message}` |
| 401 | `INVALID_ADMIN_TOKEN` | Missing/unknown token (also for a deleted form) |
| 404 | `FORM_NOT_FOUND` | Unknown slug |
| 409 | `FORM_CLOSED` | Submitting to a closed form |
| 409 | `RESPONSE_LIMIT_REACHED` | `responseCount >= maxResponses` |
| 409 | `ALREADY_SUBMITTED` | Same `browserHash` already submitted to this form |
| 413 | `PAYLOAD_TOO_LARGE` | Body over 256 KB |
| 429 | `RATE_LIMITED` | Reserved; not implemented in v1 |
| 500 | `INTERNAL_ERROR` | Unexpected; log with trace id, return generic message |

Never echo stack traces, SQL, tokens, or hashes in a response.

---

## 8. Backend rules

### 8.1 Validation (mirror on the client)

- `title` 3–120 chars; `description` ≤ 500 (blank → `null`).
- 1–20 questions; `prompt` 3–300.
- `TEXT.maxLength` 1–2000 (default 1000); `RATING` 1 ≤ min < max ≤ 10 (default 1–5).
- `CHOICE.options` 2–10 distinct, trimmed, each 1–120 chars.
- `maxResponses` null or 1–10 000.
- Answers: unknown `questionId` → 400. Duplicate `questionId` → 400. Required + missing/blank → 400. `TEXT` over limit → 400. `RATING` non-integer or out of range → 400. `CHOICE` not in options → 400 (compare exactly, no case folding).

Validation lives in Bean Validation annotations for shape, and in domain methods (`Question.createAnswer`) for meaning. Never validate only in the controller.

### 8.2 Submit transaction

```
lock form row (SELECT … FOR UPDATE)     → 404 / 409 FORM_CLOSED
compute browserHash                     → 409 ALREADY_SUBMITTED
count submissions for form              → 409 RESPONSE_LIMIT_REACHED
questions → build answers polymorphically → 400 VALIDATION_FAILED
save submission + answers (one transaction)
```

Use `@Lock(PESSIMISTIC_WRITE)` on `FormRepository.findBySlugForUpdate(String slug)`. `@Transactional` belongs on the service method, never on the controller.

### 8.3 Anonymity & duplicate guard

- Store **nothing** identifying: no IP, no user agent, no referrer, no email, no name, no precise location, no raw fingerprint.
- `browserHash = SHA-256(formId + ":" + key)` where `key` is a random string the frontend generates once and keeps in `localStorage` (sent as `X-Browser-Key`). Rationale: third-party cookies are blocked by Safari/Firefox and would silently break cross-origin submission — a header is reliable and still carries zero identity. If the header is absent, fall back to a first-party `fb_browser` cookie (HttpOnly, Secure, SameSite=Lax) generated server-side.
- The hash exists only under a unique index to enforce one submission per browser form. It is never returned by any API and never logged.
- This guard is best-effort: clearing storage allows another submission. `maxResponses` is the real backstop. Say so in the UI copy ("one response per browser").
- Frontend warning under the form: *"Don't include names or details you don't want public — the creator can read every word, and text can identify you."*

### 8.4 Tokens and slugs

- `adminToken`: 32 bytes from `SecureRandom`, Base64URL without padding (43 chars). Store only `SHA-256(token)` hex; look up by that hash on every admin call.
- `slug`: 8 chars `[A-Za-z0-9]` from `SecureRandom`; retry on unique-violation (max 5 attempts, then 500).
- Never log tokens, hashes, or full request bodies. Mask `X-Admin-Token` in any dev logging.

### 8.5 Config

`application.yml` (shared): `open-in-view: false`, Jackson `write-dates-as-timestamps: false`, `server.port: ${PORT:8080}`, Actuator exposing only `health` (`/actuator/health` is Render's health check).

`application-local.yml` (default profile, so `mvnw spring-boot:run` needs zero setup):
```yaml
spring:
  datasource:
    url: jdbc:h2:mem:anonfeedback;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE
    username: sa
    password: ""
  jpa:
    hibernate.ddl-auto: create-drop
    show-sql: true
  h2.console.enabled: true
app:
  cors.allowed-origins: http://localhost:5500,http://127.0.0.1:5500,http://localhost:3000,http://localhost:5173
```
H2 console at `http://localhost:8080/h2-console` (JDBC URL as above, user `sa`, empty password). Local-only; never enabled in prod.

`application-prod.yml` (activated by `SPRING_PROFILES_ACTIVE=prod`):
```yaml
spring:
  datasource:
    url: ${SPRING_DATASOURCE_URL}
    username: ${SPRING_DATASOURCE_USERNAME}
    password: ${SPRING_DATASOURCE_PASSWORD}
  jpa.hibernate.ddl-auto: update
app:
  cors.allowed-origins: ${APP_CORS_ALLOWED_ORIGINS}
```
Dependencies in `pom.xml`: `postgresql` with `runtime` scope, `com.h2database:h2` with `runtime` scope (local + tests). Do not parse Render's raw `DATABASE_URL` in code; copy the values from the Render Postgres info page into the three `SPRING_DATASOURCE_*` variables (`jdbc:postgresql://<host>/<db>?sslmode=require`).

`CorsConfig implements WebMvcConfigurer`: allow `GET, POST, PATCH, OPTIONS`; headers `Content-Type, X-Admin-Token, X-Browser-Key`; `allowCredentials = false`; expose nothing. Unconfigured origins are rejected, never defaulted to `*`.

---

## 9. Frontend rules

- Vanilla ES modules (`<script type="module">`), no bundler, no CDN dependencies. One shared stylesheet.
- Pages: `index.html` (builder) → `form.html?f=<slug>` (respondent) → `admin.html#token=<token>` (creator).
- API base resolution in `js/config.js` (single source of truth):
  ```js
  const PROD_API = "https://<your-service>.onrender.com";
  export const API_BASE =
    ["localhost", "127.0.0.1"].includes(location.hostname) ? "http://localhost:8080" : PROD_API;
  ```
- `js/api.js` wraps `fetch`: JSON in/out, attaches `X-Admin-Token` when given, attaches `X-Browser-Key`, turns `ProblemDetail` into an `ApiError { status, code, message, errors }`.
- **XSS is the top frontend risk** (responses are untrusted text). Build DOM with `document.createElement` + `textContent`. Never use `innerHTML`, template strings, or `insertAdjacentHTML` with server/user data. Question prompts may be inserted as text nodes only.
- Builder: add/remove/reorder questions; type selector swaps the type-specific fields (maxLength / min-max / options); client-side validation mirrors §8.1; on success show public link + admin link with copy buttons and a loud "this admin link is the only way back in" notice.
- Admin: read token from `location.hash`, stash in `sessionStorage`, then `history.replaceState` to strip it from the address bar. Show form status + response count, toggle open/close, list responses with question prompt → `displayValue`, pagination, and a manual Refresh button (no polling, no websockets). Invalid token → clear message, no retry loop.
- Respondent: fetch form, render by type (textarea with counter / star or 1–10 radio row / radio group), disable submit while in flight, show success state, and map `FORM_CLOSED`, `RESPONSE_LIMIT_REACHED`, `ALREADY_SUBMITTED` to human copy.
- Accessibility: `<label for>` on every input, `fieldset/legend` per question, visible focus ring, `aria-live="polite"` error region, errors also announced on submit.
- `vercel.json`: `cleanUrls: true`, headers `Referrer-Policy: no-referrer`, `X-Content-Type-Options: nosniff`, a CSP allowing only `'self'`, and `connect-src` for the Render API origin.

---

## 10. Commands

```powershell
# Java 21 (Maven currently resolves JDK 17 — fix it for this shell)
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"

# backend — the whole local setup, no database to install
cd backend
mvn -N wrapper:wrapper -Dmaven=3.9.9        # once, commits mvnw
.\mvnw.cmd spring-boot:run                  # http://localhost:8080/actuator/health
.\mvnw.cmd test

# frontend (any static server on 5500, so CORS origins match)
cd frontend
npx --yes serve -l 5500 .
```

Health check after every backend change: `Invoke-RestMethod http://localhost:8080/actuator/health` → `status = UP`.
Data resets on every restart (H2 in-memory) — that is intended; re-create a form through the UI when needed.

---

## 11. Testing (deliberately minimal)

Exactly two test classes:

1. `AnonFeedbackApplicationTests` — `@SpringBootTest` context loads.
2. `FeedbackFlowSmokeTest` — `@SpringBootTest(webEnvironment = RANDOM_PORT)` + `TestRestTemplate`, profile `test` (H2 in-memory, `ddl-auto=create-drop`). One test, happy path:
   create form → public fetch → submit → admin read shows 1 response with the expected `displayValue`s → close form → second submit returns 409.

Plus one duplicate-submit assertion and one "required answer missing → 400". Do not build a test pyramid; do not add Mockito-heavy unit suites in v1.

---

## 12. Deployment

**Render (backend)** — Docker, because Render has no Java runtime.

- Web Service → **Docker** → root dir `backend` → health check path `/actuator/health`.
- `Dockerfile` (write once; no local Docker needed):
  ```dockerfile
  FROM maven:3.9-eclipse-temurin-21 AS build
  WORKDIR /app
  COPY pom.xml .
  RUN mvn -B -q dependency:go-offline
  COPY src ./src
  RUN mvn -B -q -DskipTests package

  FROM eclipse-temurin:21-jre
  WORKDIR /app
  COPY --from=build /app/target/*.jar app.jar
  ENTRYPOINT ["java","-XX:MaxRAMPercentage=75","-jar","/app/app.jar"]
  ```
  Render injects `PORT`; `server.port: ${PORT:8080}` already handles it.
- Env vars in the dashboard: `SPRING_PROFILES_ACTIVE=prod`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `APP_CORS_ALLOWED_ORIGINS=https://<vercel-app>.vercel.app`.
- First deploy sets up the tables automatically (`ddl-auto: update`). If a deploy fails, check the Render build log — the only Docker-specific failure modes are a wrong root directory or a missing `mvnw`/`pom.xml`.
- Free tier sleeps after ~15 min idle → expect a 30–60 s cold start; the frontend must show a "waking the server…" state instead of a silent spinner. Verify current free-tier limits (Postgres instance expiry included) before the demo.
- Never commit `.env`; secrets live only in Render's dashboard.

**Vercel (frontend)**

- New project → root `frontend` → framework preset "Other" → no build command → output `.`.
- Update `PROD_API` in `js/config.js` before the first production deploy; redeploy the frontend whenever the backend URL changes.
- After deploying: add the Vercel domain to `APP_CORS_ALLOWED_ORIGINS` **without** a trailing slash, and confirm preflight `OPTIONS` succeeds.

---

## 13. Build order (do not skip ahead)

| Phase | Deliverable | Done when |
|---|---|---|
| 0 | Repo scaffold, `pom.xml`, wrapper, health endpoint, local H2 config | `./mvnw test` green, `/actuator/health` = UP, no DB installed |
| 1 | Entities + repositories | app boots, Hibernate creates the 5 tables, H2 console shows them |
| 2 | `POST /api/forms`, `GET /api/admin/form` | curl creates a form and reads it back with the token |
| 3 | Public fetch + submit (polymorphic validation, dedupe, cap) | three curls: 201, duplicate 409, missing required 400 |
| 4 | `GET /api/admin/responses`, `PATCH /api/admin/form` | responses listed newest-first; close/reopen reflected in `acceptingResponses` |
| 5 | Builder, respondent, admin pages | full browser flow on localhost, no console errors |
| 6 | Deploy Render + Vercel | same flow works on the live URLs from a second device |
| 7 | Polish: empty states, cold-start copy, mobile check | demo runs without touching curl |

---

## 14. Conventions

- Constructor injection only; `final` fields; no `@Autowired` on fields.
- Entities never leave the service layer — map to records in the service.
- `@Transactional` on service methods; read-only where applicable.
- SLF4J (`log.info/warn/error`), never `System.out`. Log ids and outcomes, never payloads or tokens.
- Custom exceptions extend `ApiException` carrying an `ErrorCode` + HTTP status; `GlobalExceptionHandler` (`@RestControllerAdvice`) is the only place that builds `ProblemDetail`.
- Keep methods small and names literal (`closeForm`, `countResponses`). No abbreviations except `id`, `dto`.
- Formatting: 4 spaces, one public class per file, no wildcard imports, 120-col soft limit.
- Commit style: `feat:`, `fix:`, `refactor:`, `docs:`, `test:`, `chore:`.

---

## 15. Definition of done

- [ ] Creator can build a 3-question form (one of each type) and gets both links.
- [ ] A different person, on a different device, submits anonymously and sees no account prompt.
- [ ] Creator sees that response with correct per-type rendering; ordering is newest-first.
- [ ] Closing the form blocks new submissions with a clear message; reopening restores it.
- [ ] `maxResponses` is enforced under concurrent submits (row lock, no overshoot).
- [ ] Second submit from the same browser is rejected without storing anything.
- [ ] No IP, user agent, email, or token appears anywhere in the database, logs, or API responses.
- [ ] OOP demo is explainable in one minute: `Question`/`Answer` hierarchies, `FormService` interfaces, factory methods, records — with real overrides to show.
- [ ] Local run needs Java + Maven only: no Docker, no database server, no `.sql` files.
- [ ] No dead code, no commented-out blocks, no `TODO` in the shipped paths.

---

## 16. Known trade-offs (state these, don't "fix" them silently)

1. **Losing the admin link means losing the form.** Token hashes are one-way; there is no recovery flow and no account. This is intentional.
2. **Anyone with the admin link can read responses.** It is a capability URL, not an authenticated session. The UI warns to keep it private.
3. **Anonymity is best-effort.** A determined respondent can clear `localStorage`; the response cap and the creator's judgement are the real limits.
4. **Single form per creator.** No forms list, no multi-tenancy.
5. **No spam protection beyond the cap** in v1. `RATE_LIMITED` is reserved, not implemented.
6. **Render free tier cold start** is user-visible; the frontend must handle it gracefully.
7. **Schema is JPA-managed (`ddl-auto: update`).** Convenient now, but it cannot express safe migrations (renames, backfills, drops) later. If this grew up, Flyway would replace it — do not add it now.
8. **The Dockerfile is a Render workaround, not an architectural choice.** It only exists because Render offers no Java runtime. Removing the file means moving hosts, not editing the app.
