-- The settings of the species distribution outliers that an administrator changes on the page, without a deploy.
-- The only one so far: the shown limit of the curators' page "Possible distribution outliers" (possibleOutliers.do),
-- a far record is listed from this distance to the species' other records on (Brian Fisher, 2026-12-17: start with
-- the extreme records and lower the limit as the list is worked down).
--
--   outlier_setting   key name
--     name         the setting: shown_km
--     value        its value as text: for shown_km a whole number of km from 500 to 20,000
--     changed_by   who changed it last, as the admin log names a login
--     changed_at   when
--
-- While the table or the row is missing the application uses its constant (OutlierReviewDb.SHOWN_KM, 1,000 km).
-- The application creates the table when the first setting is saved (OutlierSettingDb.ensureSchema), in the character
-- set and collation of taxon.taxon_name; this file records it and need not be run. Once the table exists the
-- statement changes nothing (safe to run twice).
-- Undo: drop table outlier_setting;   (the limit is 1,000 km again)

CREATE TABLE IF NOT EXISTS outlier_setting (
  name varchar(64) NOT NULL,
  value varchar(255) NOT NULL,
  changed_by varchar(128) NULL,
  changed_at datetime NOT NULL,
  PRIMARY KEY (name)
) ENGINE=InnoDB;
