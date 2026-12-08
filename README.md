# anon-feedback

Anonymous feedback forms: build a form, share the public link, read responses from the secret admin link. No accounts, no identifying data.

## Local development

Requires Java 21 only (Maven Wrapper included; database is H2 in memory).

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

- API: http://localhost:8080
- Health: http://localhost:8080/actuator/health
- H2 console: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:anonfeedback`, user `sa`, empty password)

Static frontend (any static server on port 5500 so CORS matches):

```powershell
cd frontend
npx --yes serve -l 5500 .
```

`frontend/serve.json` disables clean-URL rewriting (`cleanUrls: false`) so links like `/form.html?f=<slug>` are served directly and keep their query string, and rewrites `/` to `/index.html` so the builder page loads at the root. `vercel.json` uses the same `cleanUrls: false`, so the URLs the app generates behave identically on Vercel.

## Tests

```powershell
cd backend
.\mvnw.cmd test
```

## Production

See [DEPLOYMENT.md](DEPLOYMENT.md) for the full step-by-step guide (GitHub repo, Render Postgres + Docker service, Vercel, CORS, smoke tests, troubleshooting).

- Backend: Render Docker web service, root directory `backend`, health check `/actuator/health`, env vars `SPRING_PROFILES_ACTIVE=prod`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `APP_CORS_ALLOWED_ORIGINS`.
- Frontend: Vercel, root directory `frontend`, no build command, output `.`. Set the backend URL in `frontend/js/config.js`.
