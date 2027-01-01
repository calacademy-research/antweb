-- The published treatment that supports a name's current status (Brian Fisher, 2026-12-30, decision D-764): AntCat's phrase, shown in the note at the
-- top of the page of an old name and under the type status of a type specimen of that name.
--
--   status_act     key antcat_id
--     antcat_id      AntCat's id of the name (https://www.antcat.org/catalog/<id>)
--     act_html       "Synonym of Iridomyrmex anceps (Roger, 1863) in Heterick & Shattuck, 2011: 40 PDF", with its links
--
-- From the column "status act html" of AntCat's export; one row for each filled cell (about 14,600 on 30 Dec 2026).
-- Rewritten whole by every import of AntCat's names that read such cells (upload.StatusAct). No specimen, taxon, image
-- or place record is touched. The application creates the table when it starts (LoginMgr); this file records it and can be
-- run by hand (safe to run twice).
-- Undo: drop table status_act;   (the pages say what they said before; the next start creates it again)

CREATE TABLE IF NOT EXISTS status_act (
  antcat_id int NOT NULL,
  act_html text NOT NULL,
  PRIMARY KEY (antcat_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
