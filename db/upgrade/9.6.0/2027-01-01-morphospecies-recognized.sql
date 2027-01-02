-- Morphospecies that a curator recognized through a list entry which has since left its list (Brian Fisher,
-- 2027-01-01, decision D-767): a morphospecies stays on a place's list only while an AntWeb specimen from that place
-- carries the name. Before the daily update takes such an entry off, it writes the name here, so the name stays
-- "curated" wherever its specimens are (ListView.vettedCondition reads this table too).
--
--   morphospecies_recognized     key taxon_name
--     taxon_name     the morphospecies (AntWeb key)
--     geolocale_id   the place whose list the first such entry was on
--     source         the source that entry had (curator, speciesListTool, ...)
--     recorded       when it was written
--
-- Written by home.MorphoLocalSpecimen; never emptied. The application creates the table when it starts (LoginMgr);
-- this file records it and can be run by hand (safe to run twice).
-- By hand: give the table the character set and collation of taxon.taxon_name (show full columns from taxon like
-- 'taxon_name'), as the application does; with another collation the Curated views cannot compare the names.
-- Undo: drop table morphospecies_recognized;   (names recognized only here are then uncurated again; the removed list
-- rows are in list_removal_log and are not put back by dropping this table)

CREATE TABLE IF NOT EXISTS morphospecies_recognized (
  taxon_name varchar(128) NOT NULL,
  geolocale_id int NULL,
  source varchar(64) NULL,
  recorded datetime NOT NULL,
  PRIMARY KEY (taxon_name)
) ENGINE=InnoDB;
