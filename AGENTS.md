# Working on IndoorNav

- Keep the Java Android app, Spring Boot, MySQL/Flyway, FastAPI, Joblib, KNN and A* stack.
- Preserve real data and active model artifacts. Test with isolated database instances, temporary model directories and explicit synthetic fixtures.
- Add a new Flyway migration for schema changes. Preserve V1/V2 and previously applied checksums.
- Carry building, floor and dataset mode through capture, upload, model selection and prediction. Use independent scan IDs and hold out entire sessions for evaluation.
- The served dashboard is `springboot-backend/src/main/resources/static/index.html`. The standalone dashboard file redirects there.
- After changing dashboard utility classes, regenerate the checked-in dashboard CSS with Tailwind CSS CLI 3.4.17 using the dashboard HTML as content. Font Awesome 6.4.0 assets are served locally.
- Use environment variables for credentials or installation paths. Keep FastAPI on loopback. Do not store signing passwords, URLs with credentials or model dumps in Git.
- Run component suites and update `docs/PROGRESS.md`, `docs/PROJECT_AUDIT.md` and `docs/TEST_REPORT.md` at meaningful checkpoints.
- Use `git status` before edits and preserve existing changes. Never run destructive database or Git operations without approval.
