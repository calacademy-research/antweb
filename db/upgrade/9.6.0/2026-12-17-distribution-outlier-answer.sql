-- The curators' answers to proposed distribution outliers (Brian Fisher, proposal of 2026-12-11: each upload group
-- answers for its own specimens, administrators for any; 2026-12-17: one answer for a species at a place covers all its
-- specimens there). One row for a species at a place, the last answer given. Kept apart
-- from distribution_outlier, whose rows are replaced at each recount, and from specimen, whose rows are replaced by
-- each upload: an answer survives both.
--
--   distribution_outlier_answer   key taxon_name, place
--     taxon_name   the species
--     place        distribution_outlier.place: "latitude,longitude" with five decimals, or "none:" and the country
--     answer       correct (the species was collected there), wrong (identification or place), unsure (stays open)
--     note         the curator's words, up to 500 characters; may be null
--     login_id     login.id of who answered
--     answered     when
--
-- The application creates the table when it is missing (OutlierAnswerDb.ensureSchema, in the character set and
-- collation of taxon.taxon_name); this file records it and can be run by hand (safe to run twice).
-- Undo: drop table distribution_outlier_answer;

CREATE TABLE IF NOT EXISTS distribution_outlier_answer (
  taxon_name varchar(128) NOT NULL,
  place varchar(64) NOT NULL,
  answer varchar(10) NOT NULL,
  note varchar(500) NULL,
  login_id int NOT NULL DEFAULT 0,
  answered datetime NOT NULL,
  PRIMARY KEY (taxon_name, place)
) ENGINE=InnoDB;
