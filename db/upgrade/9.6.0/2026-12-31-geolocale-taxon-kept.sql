-- 2027-01-01 (D-766): NO LONGER USED. Brian Fisher took back the keeping of a curator's entry beside a specimen;
-- the application no longer creates, reads or writes this table. It had 0 rows on production on 1 Jan 2027. The table
-- is left in the databases; dropping it is a separate step (drop table geolocale_taxon_kept) that needs his yes.
-- A curator's entry on the list of a place, kept when a specimen or AntCat row replaces its source (D-754).
-- The application creates this table when the site starts (CuratorEntryKept.ensureSchema); this file is the record.
-- No existing table or row is changed. Undo: drop table geolocale_taxon_kept.
-- taxon_name must have the character set and collation of taxon.taxon_name (the application copies them; check with
--   select character_set_name, collation_name from information_schema.columns
--   where table_schema = database() and table_name = 'taxon' and column_name = 'taxon_name';
-- and write them after varchar(128) if this file is ever run by hand). Without them the joins to taxon and
-- geolocale_taxon can fail with "Illegal mix of collations".
create table if not exists geolocale_taxon_kept (
  geolocale_id int not null,
  taxon_name varchar(128) not null,
  source varchar(30) not null,
  created timestamp not null default current_timestamp,
  primary key (geolocale_id, taxon_name)
) engine=InnoDB;
