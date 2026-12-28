# automate-job-application

A job application assistant that runs on your own computer. It finds jobs, scores them against your resume and fills in the application form. You review it and press Submit (auto-submit is optional).

## Features

| Feature | What it does |
|---|---|
| Search | Finds jobs on company job boards and job sites |
| Score | Rates each job against your resume with AI |
| Apply | Fills Greenhouse, Lever, Ashby and simple company forms |
| Prepare | Tailors your resume and drafts outreach messages (never sent) |
| Google Sheet | Reads jobs from your sheet and writes results back |

**Built with** Java 21, Spring Boot, SQLite, Playwright and Claude.

## Run it

You need Java 21 and the [`claude`](https://claude.com/claude-code) command, signed in.

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Then open http://localhost:8080/swagger-ui.html.

## Good to know

- Your data stays in `data/`, which is never committed.
- The app does not apply on LinkedIn, Indeed or Naukri. It can search them through JobSpy, which is against their terms.
- The React dashboard is not built yet, and no real application has been sent with this version.

More in [ARCHITECTURE.md](ARCHITECTURE.md).
