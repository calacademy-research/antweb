-- Which specimens an answer "wrong" on the curators' page "Possible distribution outliers" (possibleOutliers.do)
-- red-flagged, so that Reopen takes away exactly those flags and no other (Brian Fisher, 2026-12-23: an earlier flag
-- or issue of a specimen is kept; "wrong" flags only a specimen that has neither).
--
--   distribution_outlier_flagged   key code
--     code         specimen.code of a specimen the answer red-flagged
--     taxon_name   the answer's species     \ with place: the key of distribution_outlier_answer
--     place        the answer's place       /
--     issue        the reason written to specimen.issue; Reopen clears the specimen only while its reason is this text
--     flagged      when: at the answer, or again after an upload of the specimen's group
--
-- The application creates the table when the first answer "wrong" is saved (OutlierReviewDb.ensureFlagged), in the
-- character set and collation of taxon.taxon_name; this file records it and need not be run. Once the table exists
-- the statement changes nothing (safe to run twice). The upload step (OutlierReviewDb.reapplyWrong) never creates it.
-- Undo: reopen the answers "wrong" on the page first (that clears their flags), then
--       drop table distribution_outlier_flagged;

CREATE TABLE IF NOT EXISTS distribution_outlier_flagged (
  code varchar(128) NOT NULL,
  taxon_name varchar(128) NOT NULL,
  place varchar(64) NOT NULL,
  issue varchar(128) NOT NULL,
  flagged datetime NOT NULL,
  PRIMARY KEY (code),
  KEY distribution_outlier_flagged_place (taxon_name, place)
) ENGINE=InnoDB;
