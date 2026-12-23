-- Managing the Feedback answers (Brian Fisher, 2026-12-23: a red dot for new answers, a mark that an answer was dealt
-- with): each answer has a status, set by an administrator on feedback.do, with a note, who and when.
--
--   feedback   new columns
--     status       new (as it arrives), progress (In progress), done, noaction (No action)
--     status_note  what was done, up to 500 characters ("Fixed in #514", "Replied by email"); may be empty
--     status_by    login.id of the administrator who set the status; 0 while nobody did
--     status_at    when the status was set; null while nobody did
--
-- The rows the table has become New (the default); nothing else of them changes. The red badge for administrators
-- counts status = 'new' (hence the key).
--
-- The application adds the columns itself when they are missing (Feedback.ensureSchema, at the first answer saved or
-- the first opening of feedback.do after the deploy), so this file need not be run; it records the change and can be
-- run by hand once. Run a second time it stops at the first statement with "Duplicate column name": nothing changes.
-- Undo: alter table feedback drop key status, drop column status, drop column status_note, drop column status_by,
--       drop column status_at;

ALTER TABLE feedback
  ADD COLUMN status varchar(10) NOT NULL DEFAULT 'new',
  ADD COLUMN status_note varchar(500) NOT NULL DEFAULT '',
  ADD COLUMN status_by int NOT NULL DEFAULT 0,
  ADD COLUMN status_at datetime NULL,
  ADD KEY status (status);
