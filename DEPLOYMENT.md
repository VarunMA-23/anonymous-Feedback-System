# Deploying anon-feedback (Render + Vercel)

Two pieces, two hosts:

| Piece | Host | What it is |
|---|---|---|
| `backend/` | Render (Docker) | Spring Boot API + PostgreSQL |
| `frontend/` | Vercel (static) | Plain HTML/CSS/JS, no build step |

Deploy the backend first. The frontend needs the backend URL, and the backend needs the final Vercel URL for CORS.

---

## 0. Pre-flight checks

Run these before touching a dashboard:

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
cd "C:\Users\91888\Desktop\Java project\backend"
.\mvnw.cmd test
```

You want `BUILD SUCCESS`. Everything below assumes a green build.

Pick two globally unique names now:

- **Render service name** → becomes `https://<name>.onrender.com`
- **Vercel project name** → becomes `https://<name>.vercel.app`

The placeholder in `frontend/js/config.js` is `anon-feedback.onrender.com`, and that name is **already taken** (it returns 503). You will replace it in step 3.

---

## 1. Give the project its own GitHub repository

Important: on this machine the git root is your home folder (`C:\Users\91888`) and its `origin` points at an unrelated repo (`AI-Game`). Do **not** deploy from that. Create a clean repo for this project only.

```powershell
cd "C:\Users\91888\Desktop\Java project"
git init
git add .
git commit -m "chore: initial anon-feedback project"
```

Create an empty repo on GitHub (no README, no .gitignore), then:

```powershell
git branch -M main
git remote add origin https://github.com/<you>/anon-feedback.git
git push -u origin main
```

Check that `backend/` and `frontend/` are at the repo root on GitHub. Render and Vercel both use those paths as "root directory", so they must not be nested deeper.

`.gitignore` already excludes `target/`, `.env`, IDE folders. No secrets exist in the repo today; keep it that way.

---

## 2. Backend on Render (Docker web service + Postgres)

Render has no native Java runtime, so the existing `backend/Dockerfile` (Java 21 build → JRE image) is what runs the API. You never install Docker locally.

### 2.1 Create the database

1. Render dashboard → **New +** → **Postgres**.
2. Name it e.g. `anon-feedback-db`, choose the region closest to you (use the **same region** for the web service later), plan **Free**.
3. After it is available, open the database and copy the **Internal Database URL** (use Internal when both services are on Render; External only for connecting from your laptop).
4. It looks like `postgresql://USER:PASSWORD@HOST/DBNAME`. Split it into three values for the app:

```
SPRING_DATASOURCE_URL      = jdbc:postgresql://HOST/DBNAME?sslmode=require
SPRING_DATASOURCE_USERNAME = USER
SPRING_DATASOURCE_PASSWORD = PASSWORD
```

If the password contains `@`, `:`, `/`, or `?`, URL-decode it before putting it in the password variable (`%40` → `@`, etc.).

Spring is already configured to read exactly these names in `application-prod.yml`.

### 2.2 Create the web service

1. **New +** → **Web Service** → connect the GitHub repo from step 1.
2. Settings:

| Field | Value |
|---|---|
| Language | **Docker** |
| Name | a unique name, e.g. `anon-feedback-api` |
| Branch | `main` |
| Root Directory | `backend` |
| Dockerfile Path | `./Dockerfile` |
| Health Check Path | `/actuator/health` |
| Instance Type | **Free** |

3. Environment variables (Advanced → Add Environment Variable):

| Key | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://HOST/DBNAME?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | `USER` |
| `SPRING_DATASOURCE_PASSWORD` | `PASSWORD` |
| `APP_CORS_ALLOWED_ORIGINS` | leave for step 5, e.g. `https://placeholder.vercel.app` |

`PORT` is injected by Render automatically; `application.yml` already has `server.port: ${PORT:8080}`.

4. **Create Web Service**. First build takes ~5–10 minutes (Maven downloads dependencies inside the image).
5. Wait for the log line `Started AnonFeedbackApplication` and health status **Live**.

### 2.3 Verify the backend

```powershell
Invoke-RestMethod https://<your-service>.onrender.com/actuator/health
# -> status : UP
```

Create a throwaway form to prove the database wiring works:

```powershell
$body = @{
  title = "Deployment smoke test"
  questions = @(
    @{ type = "TEXT"; prompt = "Does this work?"; required = $true; maxLength = 200 }
  )
} | ConvertTo-Json -Depth 5

Invoke-RestMethod -Method Post `
  -Uri "https://<your-service>.onrender.com/api/forms" `
  -ContentType "application/json" -Body $body
```

A JSON response with `slug` and `adminToken` means DB + API are live. Tables are created automatically on first boot (`ddl-auto: update`).

---

## 3. Point the frontend at the real backend

Two files must agree on the backend origin, and both must be updated whenever the Render URL changes:

**`frontend/js/config.js`**

```js
const PROD_API = "https://<your-service>.onrender.com"; // no trailing slash
```

**`frontend/vercel.json`** — the `connect-src` inside `Content-Security-Policy`

```
connect-src 'self' https://<your-service>.onrender.com;
```

If you skip the second one, the UI loads but every API call is blocked by CSP with a "Refused to connect" console error.

```powershell
git add frontend/js/config.js frontend/vercel.json
git commit -m "chore: point frontend at Render API"
git push
```

---

## 4. Frontend on Vercel

1. [vercel.com](https://vercel.com) → **Add New…** → **Project** → import the same GitHub repo.
2. Configure:

| Field | Value |
|---|---|
| Framework Preset | **Other** |
| Root Directory | `frontend` |
| Build Command | *(empty)* |
| Output Directory | *(empty / default)* |
| Install Command | *(empty)* |

There is no `package.json` and no build step; Vercel serves the static files directly. `frontend/vercel.json` supplies headers and `cleanUrls: false`, which keeps `/form.html?f=<slug>` working exactly like local dev.

3. **Deploy**, then copy the production URL, e.g. `https://anon-feedback.vercel.app`.
4. Open it: the builder page must render at `/`.

---

## 5. Close the CORS loop

1. Render → your web service → **Environment** → set
   `APP_CORS_ALLOWED_ORIGINS = https://<your-app>.vercel.app`
   (exact origin, **no trailing slash**, no path).
2. Save → Render redeploys automatically.
3. Wait for **Live** again.

If you later attach a custom domain or use a stable preview alias, add each origin **comma-separated**:

```
APP_CORS_ALLOWED_ORIGINS=https://anon-feedback.vercel.app,https://feedback.example.com
```

Only listed origins are accepted; there is no `*` fallback.

---

## 6. End-to-end smoke test (do all seven)

1. `https://<backend>/actuator/health` → `UP`.
2. Preflight succeeds (this is the exact check browsers make):

```powershell
curl.exe -i -X OPTIONS "https://<backend>/api/forms" `
  -H "Origin: https://<your-app>.vercel.app" `
  -H "Access-Control-Request-Method: POST" `
  -H "Access-Control-Request-Headers: content-type,x-browser-key"
```

Expect `204` (or `200`) with `Access-Control-Allow-Origin: https://<your-app>.vercel.app`.

3. Open the Vercel site → build a form with one TEXT, one RATING, one CHOICE question → **copy both links**.
4. Open the public link on your phone or in a private window → submit. Expect the success state.
5. Open the admin link → the response appears, newest first, with correct per-type display.
6. Same browser, submit again → blocked with the "already submitted" message.
7. Admin → close the form → public submit → blocked with the closed message. Reopen it.

If all seven pass, the deployment is done.

---

## 7. Troubleshooting

| Symptom | Cause / fix |
|---|---|
| Render build fails at `COPY pom.xml` | Root Directory is not `backend`. |
| Render build fails resolving dependencies | Transient Maven Central issue; hit **Manual Deploy → Clear build cache & deploy**. |
| Service crashes on boot, `Failed to configure a DataSource` | `SPRING_PROFILES_ACTIVE=prod` missing, or one of the three `SPRING_DATASOURCE_*` vars is unset/malformed. |
| `SSL connection required` / auth error in logs | `SPRING_DATASOURCE_URL` missing `?sslmode=require`, or password not URL-decoded. |
| Health check never goes Live | Wrong health path; must be `/actuator/health` (not `/health`). |
| Browser console: CORS policy error | `APP_CORS_ALLOWED_ORIGINS` does not exactly match the browser origin (trailing slash, `http` vs `https`, or a `*.vercel.app` preview URL). |
| Browser console: "Refused to connect … CSP" | `connect-src` in `frontend/vercel.json` still points at the old backend URL. |
| Vercel shows 404 for `/form.html` | Root Directory is not `frontend`, or `vercel.json` was overwritten. |
| Admin link says invalid token | Token only lives in the URL hash; a typo or a truncated copy breaks it. There is no recovery — recreate the form. |
| First request takes 30–60 s | Render free tier slept. The UI already shows the "waking the server" message; just retry. |

---

## 8. Free-tier caveats

- **Render web service sleeps** after ~15 minutes idle → first request wakes it in 30–60 s. Expected; not a bug.
- **Render free Postgres has a limited lifetime** (currently 30 days; check the dashboard banner). When it expires, forms and responses are gone and the backend will fail to start until you point it at a new database. For a demo, export nothing and recreate the form — that is by design.
- **Vercel preview deployments** get random URLs that are not in CORS. Use the production domain, or add a stable preview alias to `APP_CORS_ALLOWED_ORIGINS`.
- **No backups**: the admin token is one-way hashed and never stored in plaintext. Losing the admin link loses the form.
- Changing either URL always means updating three places: `frontend/js/config.js`, `frontend/vercel.json` (CSP), and Render's `APP_CORS_ALLOWED_ORIGINS`.

---

## 9. Redeploying after code changes

Both hosts auto-deploy on push to `main`:

```powershell
git add .
git commit -m "feat: ..."
git push
```

- Backend change → Render rebuilds the Docker image.
- Frontend change → Vercel redeploys static files.
- Env var change → Render restarts the service.

Watch the Render **Logs** tab and the Vercel **Deployments** tab when a deploy looks stuck.
