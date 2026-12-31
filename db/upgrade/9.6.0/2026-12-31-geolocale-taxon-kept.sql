-- A curator's entry on the list of a place, kept when a specimen or AntCat row replaces its source (D-754).
-- The application creates this table when the site starts (CuratorEntryKept.ensureSchema); this file is the record.
-- No existing table or row is changed. Undo: drop table geolocale_taxon_kept.
create table if not exists geolocale_taxon_kept (
  geolocale_id int not null,
  taxon_name varchar(128) not null,
  source varchar(30) not null,
  created timestamp not null default current_timestamp,
  primary key (geolocale_id, taxon_name)
) engine=InnoDB default charset=utf8mb4;
