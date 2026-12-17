-- Species distribution outliers (Brian Fisher, proposal of 2026-12-11): the specimens of a valid ant species that lie
-- far outside the species' other records (start: more than 1,000 km from the nearest other place of the species, or
-- the species' only specimen of its bioregion with at least 10 elsewhere), whose country AntCat's type locality does
-- not explain and where the species is not introduced. One row per specimen, replaced whole by OutlierDb.fill (the
-- rules: curate/OutlierRules). Nothing reads it yet; the weekly job, the admin counts and the curators' page follow.
--
--   distribution_outlier   key code
--     code                 specimen.code
--     taxon_name           the species
--     reason               far, only in bioregion
--     km                   far: whole kilometres to the nearest other place of the species; else null
--     nearest_code         far: a specimen of that nearest place; else null
--     group_id             specimen.access_group, the upload group that answers for the record
--     computed             when the row was written
--
-- The application creates the table when it is missing (OutlierDb.ensureSchema, in the character set and collation of
-- taxon.taxon_name); this file records it and can be run by hand (safe to run twice). Undo: drop table distribution_outlier;

CREATE TABLE IF NOT EXISTS distribution_outlier (
  code varchar(128) NOT NULL,
  taxon_name varchar(128) NOT NULL,
  reason varchar(20) NOT NULL,
  km int NULL,
  nearest_code varchar(128) NULL,
  group_id int NOT NULL DEFAULT 0,
  computed datetime NULL,
  PRIMARY KEY (code),
  KEY distribution_outlier_group (group_id),
  KEY distribution_outlier_taxon (taxon_name)
) ENGINE=InnoDB;
