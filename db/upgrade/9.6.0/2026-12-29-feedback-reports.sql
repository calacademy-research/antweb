-- Reports of something amiss (Brian Fisher, 2026-12-29, decision D-743): the link "See something amiss? Let us know."
-- opens the feedback form; the report is kept with the upload group of its record and that group's curator is told.
--
--   feedback   new columns
--     group_id     ant_group.id of the upload group of the reported record (a specimen's own; a collection's or a
--                  locality's when all its specimens are of one group); 0 for none and for every other answer
--     notified_at  when the notice of the report was handed to the mail server; null while it waits (the daily
--                  update sends what waits, so a report is never lost to a limit on email)
--
-- The rows the table has keep 0 and null; nothing else of them changes. No specimen, taxon, image or place record
-- is touched.
--
-- The application adds the columns itself when they are missing (Feedback.ensureSchema, at the first answer saved or
-- the first opening of feedback.do after the deploy), so this file need not be run; it records the change and can be
-- run by hand once. Run a second time it stops with "Duplicate column name": nothing changes.
-- Undo: alter table feedback drop column group_id, drop column notified_at;

ALTER TABLE feedback
  ADD COLUMN group_id int NOT NULL DEFAULT 0,
  ADD COLUMN notified_at datetime NULL;
