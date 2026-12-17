-- The curators' answers to proposed distribution outliers (Brian Fisher, proposal of 2026-12-11: each upload group
-- answers for its own specimens, administrators for any). One row for a specimen, the last answer given. Kept apart
-- from distribution_outlier, whose rows are replaced at each recount, and from specimen, whose rows are replaced by
-- each upload: an answer survives both.
--
--   distribution_outlier_answer   key code
--     code         specimen.code
--     taxon_name   the name the specimen was proposed under when it was answered; an answer counts only while the
--                  specimen is still proposed under that name
--     answer       correct (the species was collected there), wrong (identification or place), unsure
--     note         the curator's words, up to 500 characters; may be null
--     login_id     login.id of who answered
--     answered     when
--
-- The application creates the table when it is missing (OutlierAnswerDb.ensureSchema, in the character set and
-- collation of taxon.taxon_name); this file records it and can be run by hand (safe to run twice).
-- Undo: drop table distribution_outlier_answer;

CREATE TABLE IF NOT EXISTS distribution_outlier_answer (
  code varchar(128) NOT NULL,
  taxon_name varchar(128) NOT NULL,
  answer varchar(10) NOT NULL,
  note varchar(500) NULL,
  login_id int NOT NULL DEFAULT 0,
  answered datetime NOT NULL,
  PRIMARY KEY (code)
) ENGINE=InnoDB;
