-- "Checked, right" for dates of 1905 (Brian Fisher, 2026-12-29, decision D-742): the upload report lists a date of 1905
-- that a spreadsheet may have made from a year (D-690) until a curator marks it on datesToCheck.do.
--
--   specimen_date_checked   key code, field
--     code         specimen.code
--     field        start, end or determined: which date of the specimen
--     date_value   the date that was checked (1905-04-23); another date is listed again
--     checked_by   login.name
--     checked_on   when (the server's time)
--
-- No specimen, taxon, image or place record is touched. The application creates the table with the first mark
-- (CheckedDates.ensureSchema); this file records it and can be run by hand (safe to run twice).
-- Undo: drop table specimen_date_checked;   (every date of 1905 is then listed again)

CREATE TABLE IF NOT EXISTS specimen_date_checked (
  code varchar(128) NOT NULL,
  field varchar(10) NOT NULL,
  date_value varchar(20) NOT NULL,
  checked_by varchar(60) NOT NULL,
  checked_on datetime NOT NULL,
  PRIMARY KEY (code, field)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
