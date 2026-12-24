-- Unidentified material for the local test site (tools/localsite of the local-site branch; its seed.py has a few
-- "(indet)" specimens only). The searches Brian Fisher asked for on 23 Dec 2026 (the general rule of taxonomic counts:
-- "a specimen contributes to taxonomic counts up to the finest rank at which it has been identified, and no further"):
--   A  genus Lioponera: 2 named species, 2 morphospecies and "Lioponera (indet)": 170 specimens of the four species,
--      10 of them imaged (longitarsus 60/4, vespula 50/3, mg001 40/3, mg002 20/0), 50 "(indet)", 4 imaged.
--      Species list: "4 species (2 named, 2 morphospecies) · 220 specimens · 14 imaged specimens" and
--      "3 species with images · 50 specimens identified only to genus (4 imaged): show them"
--   B  genus Parasyscia: only "(indet)" specimens, 37, 12 imaged:
--      "0 species · 37 specimens · 12 imaged specimens. All 37 are identified only to genus."
--   C  collection code INDETFX-C: 2 specimens of Ooceraea biroi (1 imaged), 1 "Ooceraea (indet)", 1 specimen
--      identified only to subfamily (genus "(dorylinae)", imaged), 1 identified only to family (genus
--      "(formicidae)"), 1 of an unrecognized name (Ooceraea notinantcat) and 1 of an unidentifiable name (Ooceraea
--      dubia, imaged):
--      "1 species · 7 specimens · 3 imaged specimens" and "1 species with images · 3 specimens identified to genus or
--      higher (1 imaged): show them · 2 unidentifiable or unrecognized names (2 specimens, 1 imaged): listed below"
--   D  collection code AUDITFX-D (the audit rows of 23 Dec 2026, 15:10; tests named test_audit_...): 2 specimens of
--      Ooceraea biroi (1 imaged); 2 of "Notagenus xyz", an unrecognized name of a genus AntCat does not know (1
--      imaged); and, NOT ANTS, stored with the status "unrecognized" as on production since the May clean-up: 3
--      "Teleogryllus (indet)" (Gryllidae, 1 imaged) and 1 "Pristocera sp1" (Bethylidae). With the Family box cleared:
--      "1 species · 8 specimens · 3 imaged specimens" and "1 species with images · 1 unrecognized name (2 specimens,
--      1 imaged): listed below · 4 specimens in other families (not ants; 1 imaged): listed below"
--   E  collection code AUDITFX-E: ten species of Eusphinctus (e01 to e10; a genus of its own, so the searches
--      by genus above find what they found), one imaged specimen each, one imaged
--      "Eusphinctus (indet)" and one imaged specimen of an unrecognized name: Compare images compares the ten species
--      without its chooser ("(indet)" does not count toward the 10)
-- The genus rows of the fixture's genera (taxon; the genus list counts valid genera and morphogenera) are added too:
-- restart the site after loading (run.sh refresh), so the names kept in memory include them.
-- All in Madagascar, Diana. Codes indetfx-*. Load after the seed (it can be loaded again):
--   tools/localsite/run.sh --name NAME mysql < tools/localsite/indet-fixture.sql
-- Used by tests/e2e/test_browser.py (the tests named test_indet_...), which skip on a site without these specimens.
delete from image where image_of_id like 'indetfx-%';
delete from specimen where code like 'indetfx-%';
drop temporary table if exists indet_fx_names;
create temporary table indet_fx_names (fx char(1), subfamily varchar(64), genus varchar(64), species varchar(64), status varchar(30), n int, imaged int, family varchar(64) default 'formicidae');
insert into indet_fx_names (fx, subfamily, genus, species, status, n, imaged) values
  ('a', 'dorylinae', 'lioponera', 'longitarsus', 'valid', 60, 4),
  ('a', 'dorylinae', 'lioponera', 'vespula', 'valid', 50, 3),
  ('a', 'dorylinae', 'lioponera', 'mg001', 'morphotaxon', 40, 3),
  ('a', 'dorylinae', 'lioponera', 'mg002', 'morphotaxon', 20, 0),
  ('a', 'dorylinae', 'lioponera', '(indet)', 'indetermined', 50, 4),
  ('b', 'dorylinae', 'parasyscia', '(indet)', 'indetermined', 37, 12),
  ('c', 'dorylinae', 'ooceraea', 'biroi', 'valid', 2, 1),
  ('c', 'dorylinae', 'ooceraea', '(indet)', 'indetermined', 1, 0),
  ('c', 'dorylinae', '(dorylinae)', '(indet)', 'indetermined', 1, 1),
  ('c', '(formicidae)', '(formicidae)', '(indet)', 'indetermined', 1, 0),
  ('c', 'dorylinae', 'ooceraea', 'notinantcat', 'unrecognized', 1, 0),
  ('c', 'dorylinae', 'ooceraea', 'dubia', 'unidentifiable', 1, 1),
  ('d', 'dorylinae', 'ooceraea', 'biroi', 'valid', 2, 1),
  ('d', 'myrmicinae', 'notagenus', 'xyz', 'unrecognized', 2, 1),
  ('e', 'dorylinae', 'eusphinctus', 'e01', 'valid', 1, 1), ('e', 'dorylinae', 'eusphinctus', 'e02', 'valid', 1, 1),
  ('e', 'dorylinae', 'eusphinctus', 'e03', 'valid', 1, 1), ('e', 'dorylinae', 'eusphinctus', 'e04', 'valid', 1, 1),
  ('e', 'dorylinae', 'eusphinctus', 'e05', 'valid', 1, 1), ('e', 'dorylinae', 'eusphinctus', 'e06', 'valid', 1, 1),
  ('e', 'dorylinae', 'eusphinctus', 'e07', 'valid', 1, 1), ('e', 'dorylinae', 'eusphinctus', 'e08', 'valid', 1, 1),
  ('e', 'dorylinae', 'eusphinctus', 'e09', 'valid', 1, 1), ('e', 'dorylinae', 'eusphinctus', 'e10', 'valid', 1, 1),
  ('e', 'dorylinae', 'eusphinctus', '(indet)', 'indetermined', 1, 1),
  ('e', 'dorylinae', 'eusphinctus', 'notinantcat', 'unrecognized', 1, 1);
insert into indet_fx_names (fx, subfamily, genus, species, status, n, imaged, family) values
  ('d', 'gryllinae', 'teleogryllus', '(indet)', 'unrecognized', 3, 1, 'gryllidae'),
  ('d', 'pristocerinae', 'pristocera', 'sp1', 'unrecognized', 1, 0, 'bethylidae');
drop temporary table if exists indet_fx_numbers;
create temporary table indet_fx_numbers (i int primary key);
insert into indet_fx_numbers with recursive seq (i) as (select 1 union all select i + 1 from seq where i < 60) select i from seq;
drop temporary table if exists indet_fx_rows;
create temporary table indet_fx_rows as
  select concat('indetfx-', t.fx, '-', replace(replace(replace(t.genus, '(', ''), ')', ''), ' ', ''), '-', replace(replace(t.species, '(', ''), ')', ''), '-', lpad(n.i, 3, '0')) code,
         t.fx, t.subfamily, t.genus, t.species, t.status, n.i <= t.imaged imaged, t.family
    from indet_fx_names t join indet_fx_numbers n on n.i <= t.n;
drop temporary table if exists indet_fx_one;
create temporary table indet_fx_one as select * from specimen where code = 'casent0172015';
update indet_fx_one set flag = null, issue = null, type_status = null, subspecies = null, country = 'Madagascar', adm1 = 'Diana', family = 'formicidae',
    caste = 'worker', subcaste = null, image_count = 0;
drop temporary table if exists indet_fx_specimens;
create temporary table indet_fx_specimens as select o.* from indet_fx_one o join indet_fx_rows r on 1 = 0;
insert into indet_fx_specimens select o.* from indet_fx_one o join indet_fx_rows r;
set @i := 0;
update indet_fx_specimens set code = concat('tmp-', (@i := @i + 1));
drop temporary table if exists indet_fx_numbered;
create temporary table indet_fx_numbered as select r.*, row_number() over (order by r.code) k from indet_fx_rows r;
update indet_fx_specimens s join indet_fx_numbered r on s.code = concat('tmp-', r.k)
   set s.code = r.code, s.family = r.family, s.subfamily = r.subfamily, s.genus = r.genus, s.species = r.species, s.status = r.status,
       s.taxon_name = concat(r.subfamily, r.genus, ' ', r.species), s.original_taxon_name = concat(r.subfamily, r.genus, ' ', r.species),
       s.collectioncode = concat(if(r.fx in ('d', 'e'), 'AUDITFX-', 'INDETFX-'), upper(r.fx)), s.localitycode = concat(if(r.fx in ('d', 'e'), 'AUDITFX-', 'INDETFX-'), upper(r.fx)),
       s.image_count = if(r.imaged, 3, 0);
insert into specimen select * from indet_fx_specimens;
insert into image (id, shot_type, source_table, image_of_id, shot_number, artist, copyright, license, upload_date, has_tiff, image_upload_id)
select m.id + row_number() over (order by r.code, n.shot), n.shot, 'specimen', r.code, 1, 1, 1, 1, '2026-11-20 09:00:00', 0, 1
  from (select max(id) id from image) m, indet_fx_rows r, (select 'h' shot union all select 'p' union all select 'd') n
 where r.imaged;
-- the genus rows: valid genera of ants; a genus name AntCat does not know; the non-ant genera as they are stored
delete from taxon where taxon_name in ('dorylinaeeusphinctus', 'dorylinaelioponera', 'dorylinaeparasyscia', 'dorylinaeooceraea', 'myrmicinaenotagenus', 'gryllinaeteleogryllus', 'pristocerinaepristocera');
drop temporary table if exists indet_fx_genus;
create temporary table indet_fx_genus as select * from taxon where taxon_name = 'formicinaecamponotus';
drop temporary table if exists indet_fx_genera;
create temporary table indet_fx_genera (family varchar(64), subfamily varchar(64), genus varchar(64), status varchar(30));
insert into indet_fx_genera values ('formicidae', 'dorylinae', 'eusphinctus', 'valid'), ('formicidae', 'dorylinae', 'lioponera', 'valid'), ('formicidae', 'dorylinae', 'parasyscia', 'valid'),
  ('formicidae', 'dorylinae', 'ooceraea', 'valid'), ('formicidae', 'myrmicinae', 'notagenus', 'unrecognized'),
  ('gryllidae', 'gryllinae', 'teleogryllus', 'unrecognized'), ('bethylidae', 'pristocerinae', 'pristocera', 'unrecognized');
drop temporary table if exists indet_fx_genus_rows;
create temporary table indet_fx_genus_rows as select o.* from indet_fx_genus o join indet_fx_genera g;
set @g := 0;
update indet_fx_genus_rows set taxon_name = concat('tmp-', (@g := @g + 1));
drop temporary table if exists indet_fx_genera_numbered;
create temporary table indet_fx_genera_numbered as select g.*, row_number() over (order by g.genus) k from indet_fx_genera g;
update indet_fx_genus_rows t join indet_fx_genera_numbered g on t.taxon_name = concat('tmp-', g.k)
   set t.taxon_name = concat(g.subfamily, g.genus), t.family = g.family, t.subfamily = g.subfamily, t.genus = g.genus, t.status = g.status,
       t.parent_taxon_name = g.subfamily;
insert into taxon select * from indet_fx_genus_rows;
drop temporary table indet_fx_genus, indet_fx_genera, indet_fx_genus_rows, indet_fx_genera_numbered;
drop temporary table indet_fx_names, indet_fx_numbers, indet_fx_rows, indet_fx_one, indet_fx_specimens, indet_fx_numbered;
