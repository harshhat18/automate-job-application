-- Same tables as the first version of the app, so its data can be copied across.
CREATE TABLE kv(key TEXT PRIMARY KEY, value TEXT NOT NULL);
CREATE TABLE answers(id INTEGER PRIMARY KEY, pattern TEXT NOT NULL, answer TEXT NOT NULL);
CREATE TABLE companies(id INTEGER PRIMARY KEY, name TEXT, ats TEXT, slug TEXT, active INTEGER DEFAULT 1, UNIQUE(ats, slug));
CREATE TABLE jobs(
  id INTEGER PRIMARY KEY, dedupe_key TEXT UNIQUE, source TEXT, company TEXT, title TEXT, location TEXT,
  url TEXT, apply_url TEXT, ats TEXT, description TEXT, score INTEGER, status TEXT DEFAULT 'found',
  created_at TEXT DEFAULT CURRENT_TIMESTAMP, sheet_row INTEGER);
CREATE TABLE tasks(
  id INTEGER PRIMARY KEY, type TEXT NOT NULL, job_id INTEGER, status TEXT NOT NULL DEFAULT 'queued',
  attempts INTEGER NOT NULL DEFAULT 0, run_after TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, error TEXT);
CREATE TABLE applications(
  id INTEGER PRIMARY KEY, job_id INTEGER UNIQUE, mode TEXT, questions_json TEXT, answers_json TEXT, screenshot TEXT,
  status TEXT, error TEXT, submitted_at TEXT, created_at TEXT DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE research(job_id INTEGER PRIMARY KEY, summary TEXT, domain TEXT, people_json TEXT DEFAULT '[]', created_at TEXT DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE tailored(job_id INTEGER PRIMARY KEY, resume_markdown TEXT, changes_json TEXT, gaps_json TEXT, created_at TEXT DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE outreach(id INTEGER PRIMARY KEY, job_id INTEGER, person TEXT, email TEXT, mode TEXT, draft_json TEXT, created_at TEXT DEFAULT CURRENT_TIMESTAMP, UNIQUE(job_id, person, mode));
CREATE TABLE api_usage(source TEXT, date TEXT, calls INTEGER DEFAULT 0, PRIMARY KEY(source, date));
