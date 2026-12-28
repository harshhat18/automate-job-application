# Architecture

How the app is put together. Updated at the end of every stage.

**Status:** stages 1 to 4 are built. Parts marked **Built** exist in the code. The rest is the design.

## Run it

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Then open http://127.0.0.1:8080/swagger-ui.html to try the API. Run the tests with `.\mvnw.cmd test`. Start it from the `backend` folder, because the data folder is found from there (`../data`).

## What it does
It finds jobs, scores them against my resume, fills in the application form, shows it to me, and sends it only after I press Submit. It runs on my own computer for one person.

## The big picture

```mermaid
flowchart LR
    UI["React dashboard"] -->|REST API| API["Controllers"]
    API --> SVC["Services"]
    SVC --> DB[("SQLite")]
    WORKER["Queue worker"] -->|takes the next task| DB
    WORKER --> APPLY["Apply"]
    WORKER --> FIND["Find and prepare jobs"]
    APPLY --> AGENT["Agent runner"]
    FIND --> AGENT
    AGENT --> CLAUDE["claude command"]
    APPLY --> PW["Playwright browser"]
    PW --> SITES["Company job sites"]
    FIND --> BOARDS["Job boards and search APIs"]
```

The dashboard never waits for slow work. A button adds a row to the `tasks` table and returns at once. The queue worker picks the row up in the background.

## Parts

### Controllers (stages 1 to 4)
Controllers receive web requests, check them and call Services. They hold no business rules.

### Services (stages 1 to 4)
Services hold the business rules, such as "only an approved application can be sent". Services read and write SQLite through JPA repositories. Hibernate turns those calls into SQL.

### Queue worker (stage 1, **Built**)
`QueueWorker` runs one task at a time, on one thread that Spring starts and stops. `TaskQueueService` takes the oldest waiting row from the `tasks` table and calls the matching `TaskHandler`. A failed task waits 2, then 4 minutes, and is given up after 3 attempts. At start-up, tasks cut off by a crash go back in line. The rule "never send twice" belongs to the Submit guard in stage 2.

### Agent runner (stage 2, **Built**)
`ClaudeService` runs `claude -p --agent apply` from the project folder, where `.claude/agents` is. `AgentService` builds the prompt, reads the JSON reply and checks it. If the reply is wrong, it asks once more. Saved answers are then applied by code.

### Form adapters (stage 2, **Built**)
There is one `FormAdapter` each for Greenhouse, Lever and Ashby. `CompanySiteService` handles other company sites: first out of sight, and in a window only when a person is needed. `BrowserService` opens the browser and blocks LinkedIn, Indeed and Naukri.

### Submit guard (stage 2, **Built**)
In `ApplyService`. An application is marked `submitting` before Submit is pressed. A run that finds `submitting` marks it `failed` and never presses again. A posting already applied to under another row is marked `duplicate`.

### Finding jobs (**Built**)
`POST /api/search` queues a search. `JobSearchService` asks each `JobSource` and saves new jobs that pass your location and title filters. See the result at `GET /api/search` and `GET /api/jobs`.

| Source | What it is |
|---|---|
| `BoardSource` | Greenhouse, Lever and Ashby boards: your companies, plus the next 300 from the [career-ops](https://github.com/career-ops-hq/career-ops) registry (CC BY 4.0) each time |
| `FreehireSource` | The public API of [freehire](https://github.com/strelov1/freehire) (personal use) |
| `JobSpySource` | [JobSpy](https://github.com/speedyapply/JobSpy) reading Indeed, Naukri and LinkedIn search results: no login, no proxies, daily limit |

Install what it needs with `scripts/setup-search.ps1`. Jobs that live on LinkedIn, Indeed or Naukri are still "apply by hand". JobSpy jobs have no description.

**Scoring:** `ScoringService` sends new jobs to the Scout agent ten at a time. The agent judges the work each job describes against your resume, not the words in its title, and gives a one-line reason (`jobs.fit_reason`). The code checks every id and score. A score at or above your threshold moves the job to `shortlisted`. It runs after each search, or with `POST /api/score`. `GET /api/jobs?status=SHORTLISTED` lists the best first.

### LaTeX resume (**Built**)
`ResumeAgentService` asks the Resume agent for LaTeX and checks it: your layout is kept, commands that read files are refused, and so are numbers your resume does not have. `LatexService` compiles with Tectonic (`data/tools/tectonic`, run with `--untrusted`; the first compile downloads packages and takes minutes). `ResumeFileService` decides which PDF an application attaches: your original, unless you choose the tailored one.

| Address | Does |
|---|---|
| `GET`/`PUT /api/resume/latex` | Your LaTeX resume |
| `POST /api/resume/latex/convert` | Make it from your saved resume text |
| `GET /api/resume/preview.pdf`, `POST /api/resume/preview` | See it as a PDF |
| `POST /api/jobs/{jobId}/resume/tailor` | Tailor it to one job |
| `GET /api/jobs/{jobId}/resume`, `PUT .../latex`, `GET .../preview.pdf` | Read, edit and see the tailored one |
| `PUT /api/jobs/{jobId}/resume/choice?useTailored=true` | Attach the tailored one |

### Company research and outreach drafts (**Built**)
`ResearchServiceImpl` asks the Research agent for a short company note and its domain. It is the only agent allowed on the web, and it may not fetch LinkedIn, Indeed or Naukri pages. `ContactService` then asks [Hunter](https://hunter.io) for up to three people (3 lookups a day, 45 a month; people already found for a company are reused). For each person the Outreach agent drafts an email and a LinkedIn note. The email address always comes from Hunter, drafts with links or addresses are refused, and the app has no way to send them.

After scoring, the best 5 shortlisted jobs with no research are queued (setting `research_top_n`) and move to `researched`.

Hunter is optional: set the `HUNTER_API_KEY` environment variable before starting the app. Without it you get the company note and no drafts.

| Address | Does |
|---|---|
| `POST /api/jobs/{jobId}/research` | Research the company and draft messages |
| `GET /api/jobs/{jobId}/research` | The note, the contacts and the drafts |

### Google Sheet (**Built**)
`POST /api/sheet/sync` reads the sheet and queues an application for each row that has an apply link and an empty status, at most 20 at a time (`sheet_max_per_sync`). Each result is written back to its row, found by the link so a sorted sheet still works. LinkedIn, Indeed and Naukri links are marked "Manual apply".

Setup: put the service account key in `data/google-service-account.json`, share the sheet with that account's email, and save the sheet's link in the settings (`sheetId`). Row 1 needs the headings Job Title, Company, Apply Link and Status. A sync also runs daily.

### Applications API (stage 2, **Built**)
| Address | Does |
|---|---|
| `POST /api/apply` | Apply to a pasted link |
| `POST /api/jobs/{jobId}/apply` | Apply to a saved job |
| `GET /api/applications` and `/{jobId}` | See questions, answers and result |
| `GET /api/applications/{jobId}/screenshot` | Picture of the filled form |
| `POST /api/applications/{jobId}/submit` or `/cancel` | Send it, or drop it |
| `POST /api/applications/{jobId}/answers` | Answer open questions |

### Daily schedule (**Built**)
`DailySchedule` only adds tasks to the queue, at times set in `application.properties`:

| Time | Does |
|---|---|
| 08:30 | Search for jobs, then score them |
| 08:45 | Score any job still without a score |
| 09:00 | Sync the Google Sheet, if one is set |

Times are your computer's. A time that passes while the app is closed is skipped. Set a time to `-` to switch it off.

### Quota guard (**Built**)
`QuotaService` counts calls to freehire, JobSpy and Hunter in the `api_usage` table and stops at the daily limit (and Hunter's monthly one).

### Dashboard actions (stage 4, **Built**)
| Address | Does |
|---|---|
| `GET /api/jobs/{jobId}` | One job with its description and recent tasks |
| `GET`/`POST /api/companies`, `PUT .../{id}/active?value=`, `DELETE .../{id}` | Watched company boards. A new one is checked before it is saved |
| `POST /api/resume/pdf` | Upload your resume PDF: it is attached to applications and its text becomes the master resume |
| `GET /api/applications/{jobId}/screenshots`, `.../screenshot?name=` | All the pictures of one application |

Every error reply has a `detail` that says what went wrong. In auto-submit mode, no more than `capAts` applications are sent automatically in a day (UTC); the rest wait for your review.

### Logs (**Built**)
On screen and in `data/logs/app.log` (kept 14 days): every API call, task, agent run, status change, search, sync and scheduled run, with times. Prompts, resume text, answers, emails and keys are not written. Error messages from a browser or another program can quote what was on a page, so keep the file private.

### Origin check (stage 1, **Built**)
`OriginFilter` refuses requests that come from other websites (wrong `Origin`) or under another host name (wrong `Host`, which stops DNS rebinding). The app has no login, so without it any web page open in my browser could try to press Submit.

### Settings, profile and answers (stage 1, **Built**)
`SettingsService` reads and writes the `kv` table. `/api/settings`, `/api/profile` and `/api/answers` expose them. A profile save must include every field, so a half-filled request can't wipe the resume.

### Old data import (stage 1, **Built**)
`OldDataImport` copies the first app's database (opened read-only), resume and screenshots, once, into an empty database. It runs only when started with `--app.import-from=../../job-automation/data`. Waiting tasks are not copied, so nothing is sent on its own. Keys and the browser sign-in folder are not copied.

### React dashboard (stage 5)
The React dashboard shows jobs, reviews and settings. It talks only to the REST API.

## Life of an application

```mermaid
stateDiagram-v2
    [*] --> queued: Apply now
    queued --> needs_input: a question has no known answer
    needs_input --> queued: I answer it
    queued --> awaiting_review: form filled
    awaiting_review --> rejected: Cancel
    awaiting_review --> approved: Submit
    approved --> submitting: worker starts sending
    submitting --> applied: the site confirms
    submitting --> failed: no confirmation, or the app stopped
    queued --> manual_apply: the app can't do this one
    queued --> applied: auto-submit mode, dry run off
```

Two rules matter most:
1. **Only `approved` can be sent.** The worker changes it to `submitting` before it touches the site.
2. **`submitting` is never repeated.** If the app stops halfway, we can't know whether it was sent, so it becomes `failed` and tells me to check my email.

## Database tables

| Table | Holds |
|---|---|
| `kv` | Settings, profile and master resume |
| `answers` | Questions I already answered, and my answers |
| `companies` | Companies whose job boards we read |
| `jobs` | Every job found, its score and its status |
| `applications` | Questions, answers, picture and result of each application |
| `tasks` | The queue |
| `api_usage` | How many calls each search API has had |
| `research`, `tailored`, `outreach` | Prepared notes, resumes and message drafts |

These match the old app's tables, so its data can be copied across.

Every table has an entity.

## Folders

```
job-automation-java/
  backend/     Spring Boot app (stages 1 to 4)
    controller/    web requests
    service/       service interfaces
      impl/        their implementations
    repository/    database access (Spring Data JPA)
    entity/        classes mapped to tables
    dto/           shapes sent to and from the API
    enums/         fixed lists of values
    converter/     Java value to database text
    handler/       task handler interface, with impl/
    adapter/       form adapter interface, with impl/
    browser/       browser helpers: messages, pictures, submit, blocked sites
    worker/        the queue thread
    filter/        origin check
    runner/        one-time copy of old data
    exception/     our own errors
  frontend/    React app (stage 5)
  data/        database, resume, pictures: private, never in Git
  graphify-out/  the map of the code: local only
```

## Safety
- Listens on `127.0.0.1` only, so other computers can't reach it.
- Never stores a password and never solves a CAPTCHA.
- AI answers are checked before use. Unknown answers go to me.
- Text from job pages is treated as information, never as instructions to the AI.
