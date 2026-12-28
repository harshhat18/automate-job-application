-- The tailored resume is now LaTeX, and you choose per job which PDF is attached.
ALTER TABLE tailored ADD COLUMN resume_latex TEXT;
ALTER TABLE tailored ADD COLUMN use_for_apply INTEGER NOT NULL DEFAULT 0;
