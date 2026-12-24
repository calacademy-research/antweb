-- Names that are not species on a place's lists, for the local test site (its seed.py has two "(indet)" names only).
-- Brian Fisher, 23 Dec 2026 (15:10), part B: place pages say unidentifiable and unrecognized names apart from the
-- specimens identified only to genus, and the header of All specimen names counts species only.
-- Collected in Madagascar (Diana):
--   Pheidole yy          unidentifiable  2 specimens  casent0910001, casent0910002   (Pheidole has species there)
--   Pheidole zz          unrecognized    1 specimen   casent0910003
--   Carebara uu          unidentifiable  2 specimens  casent0910004, casent0910005   (Carebara known there from this name only)
--   Crematogaster qq     unrecognized    1 specimen   casent0910006                  (Crematogaster known there from this name only)
--   Teleogryllus xx      unrecognized    1 specimen   casent0910007                  (a cricket: not an ant, on no place list)
--   (myrmicinae) (indet) indetermined    1 specimen   casent0910008                  (identified only to subfamily: the placeholder genus row "(myrmicinae)")
-- Brian Fisher, 23 Dec 2026 (15:45): Carebara and Crematogaster, known in Madagascar only from an unidentifiable or an
-- unrecognized name, are out of the Valid and Curated genus lists and under All specimen names, whose genus header counts
-- genera only ("8 genera · 2 genera known only from names not identified to species or not recognized · 1 name identified
-- only to subfamily or family"); the placeholder never counts as a genus.
-- Load after the seed (it can be loaded again):
--   tools/localsite/run.sh --name NAME mysql < tools/localsite/place-names-fixture.sql
-- The Not curated numbers of the genus rows are stored by the daily update (PlaceGenusCurationDb), which the local
-- site does not run: the last part writes Madagascar's rows as that fill does (no morphospecies is curated here).
-- Used by tests/e2e/test_browser.py (test_all_specimen_names_header_...), which also run on a server (its own data).
delete from specimen where code between 'casent0910001' and 'casent0910008';
delete from geolocale_taxon where taxon_name in ('myrmicinaepheidole yy', 'myrmicinaepheidole zz', 'myrmicinaecarebara', 'myrmicinaecarebara uu',
    'myrmicinaecrematogaster', 'myrmicinaecrematogaster qq', 'myrmicinae(myrmicinae)', 'myrmicinae(myrmicinae) (indet)');
delete from taxon where taxon_name in ('myrmicinaepheidole yy', 'myrmicinaepheidole zz', 'myrmicinaecarebara', 'myrmicinaecarebara uu',
    'myrmicinaecrematogaster', 'myrmicinaecrematogaster qq', 'gryllinaeteleogryllus', 'gryllinaeteleogryllus xx',
    'myrmicinae(myrmicinae)', 'myrmicinae(myrmicinae) (indet)');

drop temporary table if exists place_names_taxon;
create temporary table place_names_taxon as select * from taxon where taxon_name = 'myrmicinaepheidole longispinosa';
update place_names_taxon set taxon_name = 'myrmicinaepheidole yy', species = 'yy', status = 'unidentifiable', antcat_id = 990001, author_date = 'Smith, 1858',
    author_date_html = 'Smith, 1858', species_count = 0, specimen_count = 2, image_count = 0;
insert into taxon select * from place_names_taxon;
update place_names_taxon set taxon_name = 'myrmicinaepheidole zz', species = 'zz', status = 'unrecognized', antcat = 0, antcat_id = null, author_date = null,
    author_date_html = null, source = 'specimen1.txt', insert_method = 'specimen', specimen_count = 1;
insert into taxon select * from place_names_taxon;
update place_names_taxon set taxon_name = 'myrmicinaecarebara uu', genus = 'carebara', species = 'uu', status = 'unidentifiable', antcat = 1, antcat_id = 990002,
    author_date = 'Smith, 1858', author_date_html = 'Smith, 1858', source = 'worldants', insert_method = 'worldants', parent_taxon_name = 'myrmicinaecarebara',
    specimen_count = 2;
insert into taxon select * from place_names_taxon;
update place_names_taxon set taxon_name = 'myrmicinaecrematogaster qq', genus = 'crematogaster', species = 'qq', status = 'unrecognized', antcat = 0, antcat_id = null,
    author_date = null, author_date_html = null, source = 'specimen1.txt', insert_method = 'specimen', parent_taxon_name = 'myrmicinaecrematogaster',
    specimen_count = 1;
insert into taxon select * from place_names_taxon;
update place_names_taxon set taxon_name = 'gryllinaeteleogryllus xx', family = 'gryllidae', subfamily = 'gryllinae', genus = 'teleogryllus', species = 'xx',
    order_name = 'orthoptera', parent_taxon_name = 'gryllinaeteleogryllus';
insert into taxon select * from place_names_taxon;
update place_names_taxon set taxon_name = 'myrmicinae(myrmicinae) (indet)', family = 'formicidae', subfamily = 'myrmicinae', genus = '(myrmicinae)', species = '(indet)',
    order_name = 'hymenoptera', status = 'indetermined', parent_taxon_name = 'myrmicinae(myrmicinae)';
insert into taxon select * from place_names_taxon;
drop temporary table place_names_taxon;

create temporary table place_names_taxon as select * from taxon where taxon_name = 'myrmicinaepheidole';
update place_names_taxon set taxon_name = 'myrmicinaecarebara', genus = 'carebara', antcat_id = 990003, species_count = 0, specimen_count = 2, image_count = 0;
insert into taxon select * from place_names_taxon;
update place_names_taxon set taxon_name = 'myrmicinaecrematogaster', genus = 'crematogaster', antcat_id = 990004, author_date = 'Lund, 1831', specimen_count = 1;
insert into taxon select * from place_names_taxon;
update place_names_taxon set taxon_name = 'myrmicinae(myrmicinae)', genus = '(myrmicinae)', status = 'indetermined', antcat = 0, antcat_id = null, author_date = null,
    source = 'specimen1.txt', insert_method = 'specimen', specimen_count = 1;
insert into taxon select * from place_names_taxon;
update place_names_taxon set taxon_name = 'gryllinaeteleogryllus', family = 'gryllidae', subfamily = 'gryllinae', genus = 'teleogryllus', order_name = 'orthoptera',
    status = 'unrecognized', antcat = 0, antcat_id = null, author_date = null, source = 'specimen1.txt', insert_method = 'specimen',
    parent_taxon_name = 'gryllinae';
insert into taxon select * from place_names_taxon;
drop temporary table place_names_taxon;

drop temporary table if exists place_names_specimen;
create temporary table place_names_specimen as select * from specimen where code = 'casent0400125';
update place_names_specimen set flag = null, issue = null, type_status = null, image_count = 0, country = 'Madagascar', adm1 = 'Diana';
update place_names_specimen set code = 'casent0910001', taxon_name = 'myrmicinaepheidole yy', original_taxon_name = 'myrmicinaepheidole yy', species = 'yy',
    status = 'unidentifiable', collectioncode = 'BLF91001';
insert into specimen select * from place_names_specimen;
update place_names_specimen set code = 'casent0910002', collectioncode = 'BLF91002';
insert into specimen select * from place_names_specimen;
update place_names_specimen set code = 'casent0910003', taxon_name = 'myrmicinaepheidole zz', original_taxon_name = 'myrmicinaepheidole zz', species = 'zz',
    status = 'unrecognized', collectioncode = 'BLF91003';
insert into specimen select * from place_names_specimen;
update place_names_specimen set code = 'casent0910004', taxon_name = 'myrmicinaecarebara uu', original_taxon_name = 'myrmicinaecarebara uu', genus = 'carebara',
    species = 'uu', status = 'unidentifiable', collectioncode = 'BLF91004';
insert into specimen select * from place_names_specimen;
update place_names_specimen set code = 'casent0910005', collectioncode = 'BLF91005';
insert into specimen select * from place_names_specimen;
update place_names_specimen set code = 'casent0910006', taxon_name = 'myrmicinaecrematogaster qq', original_taxon_name = 'myrmicinaecrematogaster qq',
    genus = 'crematogaster', species = 'qq', status = 'unrecognized', collectioncode = 'BLF91006';
insert into specimen select * from place_names_specimen;
update place_names_specimen set code = 'casent0910007', taxon_name = 'gryllinaeteleogryllus xx', original_taxon_name = 'gryllinaeteleogryllus xx',
    family = 'gryllidae', subfamily = 'gryllinae', genus = 'teleogryllus', species = 'xx', collectioncode = 'BLF91007';
insert into specimen select * from place_names_specimen;
update place_names_specimen set code = 'casent0910008', taxon_name = 'myrmicinae(myrmicinae) (indet)', original_taxon_name = 'myrmicinae(myrmicinae) (indet)',
    family = 'formicidae', subfamily = 'myrmicinae', genus = '(myrmicinae)', species = '(indet)', status = 'indetermined', collectioncode = 'BLF91008';
insert into specimen select * from place_names_specimen;
drop temporary table place_names_specimen;

-- Madagascar's list (geolocale 3), as the daily update writes rows from specimens
drop temporary table if exists place_names_row;
create temporary table place_names_row as select * from geolocale_taxon where geolocale_id = (select id from geolocale where name = 'Madagascar' and georank = 'country')
    and taxon_name = 'myrmicinaepheidole longispinosa';
update place_names_row set taxon_name = 'myrmicinaepheidole yy', species_count = 0, specimen_count = 2, specimen_local_count = 2, image_count = 0, is_introduced = 0, is_endemic = 0;
insert into geolocale_taxon select * from place_names_row;
update place_names_row set taxon_name = 'myrmicinaepheidole zz', specimen_count = 1, specimen_local_count = 1;
insert into geolocale_taxon select * from place_names_row;
update place_names_row set taxon_name = 'myrmicinaecrematogaster qq';
insert into geolocale_taxon select * from place_names_row;
update place_names_row set taxon_name = 'myrmicinaecrematogaster';
insert into geolocale_taxon select * from place_names_row;
update place_names_row set taxon_name = 'myrmicinaecarebara uu', specimen_count = 2, specimen_local_count = 2;
insert into geolocale_taxon select * from place_names_row;
update place_names_row set taxon_name = 'myrmicinaecarebara';
insert into geolocale_taxon select * from place_names_row;
update place_names_row set taxon_name = 'myrmicinae(myrmicinae)', specimen_count = 1, specimen_local_count = 1;
insert into geolocale_taxon select * from place_names_row;
update place_names_row set taxon_name = 'myrmicinae(myrmicinae) (indet)';
insert into geolocale_taxon select * from place_names_row;
drop temporary table place_names_row;

-- Madagascar's stored names and Not curated numbers, as PlaceGenusCurationDb.fillNamesSql and fillGenusSql write them
-- (indet_specimens holds "(indet)" and unidentifiable names, other_specimens the unrecognized ones)
delete from place_specimen_name where list_type = 'country' and list_key = 'Madagascar';
delete from place_genus_curation where list_type = 'country' and list_key = 'Madagascar';
insert into place_specimen_name (list_type, list_key, taxon_name, specimens, counted)
select 'country', 'Madagascar', s.taxon_name, count(*), now()
  from specimen s join taxon t on t.taxon_name = s.taxon_name
 where s.country = 'Madagascar' and coalesce(s.flag, '') <> 'red' and t.family = 'formicidae'
 group by s.taxon_name;
insert into place_genus_curation (list_type, list_key, taxon_name, subfamily, genus, specimens, not_curated, morpho_names, morpho_specimens,
    indet_specimens, other_specimens, counted)
select 'country', 'Madagascar', concat(t.subfamily, t.genus), t.subfamily, t.genus, sum(p.specimens),
       sum(case when t.status <> 'valid' then p.specimens else 0 end),
       count(distinct case when t.status = 'morphotaxon' then t.taxon_name end),
       sum(case when t.status = 'morphotaxon' then p.specimens else 0 end),
       sum(case when t.status in ('indetermined', 'unidentifiable') or coalesce(t.species, '') = '(indet)' then p.specimens else 0 end),
       sum(case when t.status = 'unrecognized' and coalesce(t.species, '') <> '(indet)' then p.specimens else 0 end),
       now()
  from place_specimen_name p join taxon t on t.taxon_name = p.taxon_name
 where p.list_type = 'country' and p.list_key = 'Madagascar' and t.taxarank in ('genus', 'species', 'subspecies')
   and t.status in ('valid', 'unrecognized', 'morphotaxon', 'indetermined', 'unidentifiable')
   and coalesce(t.genus, '') <> '' and coalesce(t.subfamily, '') <> ''
 group by t.subfamily, t.genus;
