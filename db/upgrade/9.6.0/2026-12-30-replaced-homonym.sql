-- Names that replaced a homonym (Brian Fisher, 2026-12-30, decision D-756): the page of the current name says where the
-- history under the replaced name is, and a homonym without a page answers "X is a homonym, replaced by Y".
--
--   replaced_homonym   key antcat_id
--     antcat_id            AntCat's id of the homonym (https://www.antcat.org/catalog/<id>)
--     name                 the homonym: "Anoplolepis longipes"
--     author_date          its author and year, plain text: "(Jerdon, 1851)"
--     current_taxon_name   taxon.taxon_name of the name that replaced it: "formicinaeanoplolepis gracilipes"
--     current_name         that name as written: "Anoplolepis gracilipes"
--     has_history          1: the homonym was in use as a name (its history has a line about its status), so the line is shown
--
-- Rewritten whole by every import of AntCat's names that read such rows (upload.ReplacedHomonyms). No specimen, taxon,
-- image or place record is touched. The application creates the table when it starts (LoginMgr); this file records it and
-- can be run by hand (safe to run twice).
-- Undo: drop table replaced_homonym;   (the pages show no line; the next start creates it again)

CREATE TABLE IF NOT EXISTS replaced_homonym (
  antcat_id int NOT NULL,
  name varchar(128) NOT NULL,
  author_date varchar(100) NOT NULL DEFAULT '',
  current_taxon_name varchar(128) NOT NULL,
  current_name varchar(128) NOT NULL DEFAULT '',
  has_history tinyint NOT NULL DEFAULT 0,
  PRIMARY KEY (antcat_id),
  KEY rh_current (current_taxon_name),
  KEY rh_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
