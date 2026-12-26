-- The history of AntCat's spellings, by AntCat taxon ID (Brian Fisher, 2026-12-24; D-613).
-- Nothing to run by hand: the application makes the tables (SpellingHistoryDb.ensureSchema, same DDL, with the
-- character set and collation of taxon.taxon_name) at the first AntCat import with spelling=report or apply in
-- etc/name-update.properties. Without that line nothing is created or written. This file is the record.
--
--   antcat_spelling_history  one row per AntCat ID and change of name between two complete AntCat files. kind:
--                            respelling (followed by itself), combination, rank, other, respelling_status (held until
--                            decision = 'yes'). Names without subfamily, small letters.
--   antcat_last_names        the names of the last complete AntCat file; the next file is compared with it.
--
-- Off again: remove the spelling line. The moves of one night are undone as in 8.113/2026-10-20-specimen-name-update.sql.
-- Remove: DROP TABLE antcat_spelling_history, antcat_last_names, specimen_name_decision;

CREATE TABLE IF NOT EXISTS antcat_spelling_history (
  id int NOT NULL AUTO_INCREMENT,
  antcat_id int NOT NULL,
  old_name varchar(128) NOT NULL,
  new_name varchar(128) NOT NULL,
  kind varchar(24) NOT NULL,
  old_status varchar(40) NULL,
  new_status varchar(40) NULL,
  first_seen date NOT NULL,
  recorded datetime NOT NULL,
  decision varchar(3) NULL,
  decided_by varchar(60) NULL,
  decided_on date NULL,
  note varchar(300) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY one_change (antcat_id, old_name, new_name, first_seen),
  KEY by_old_name (old_name)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS antcat_last_names (
  antcat_id int NOT NULL,
  subfamily varchar(64) NOT NULL,
  genus varchar(64) NOT NULL,
  species varchar(64) NOT NULL,
  subspecies varchar(64) NOT NULL,
  status varchar(40) NOT NULL,
  PRIMARY KEY (antcat_id)
) ENGINE=InnoDB;

--   specimen_name_decision   a person's decision for one specimen under one uploaded name (homonyms and divided species):
--                            it holds only while the specimen is uploaded under that name, and is no rule for the name.
CREATE TABLE IF NOT EXISTS specimen_name_decision (
  code varchar(128) NOT NULL,
  old_name varchar(128) NOT NULL,
  antcat_id int NOT NULL,
  decided_by varchar(60) NULL,
  decided_on date NULL,
  note varchar(300) NULL,
  PRIMARY KEY (code, old_name)
) ENGINE=InnoDB;
