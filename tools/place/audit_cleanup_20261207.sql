-- audit_cleanup_20261207.sql: duplicate and outdated adm1 rows of Bangladesh, Estonia, Guinea-Bissau and Ghana.
--
-- Why: Brian Fisher, 2026-12-07 (place follow-ups; the audit of 2026-12-05, claude/adm1-hierarchy-audit.md section C
-- and D). One place had two valid adm1 rows, and Ghana still had the regions of before 2018:
--   Bangladesh     14 valid rows for 8 divisions ("Dhaka" and "Dhaka Division", ...): the plain name stays valid,
--                  the "... Division" row and two unlinked spellings become other names of it.
--   Estonia        16 valid rows for 15 counties ("Tartu" and "Tartumaa"): Tartumaa stays; the 15 unlinked
--                  "... County" rows become other names of their county.
--   Guinea-Bissau  "Bolama and Bijagos" beside "Bolama/Bijagós": the second stays (ISO: Bolama / Bijagós).
--   Ghana          9 valid regions; ISO 3166-2 has 16 since 2018: the 7 new regions are added as valid adm1s (Ahafo,
--                  Bono, Bono East, North East, Oti, Savannah, Western North). Brong-Ahafo (not valid, no specimens)
--                  was split in three and stays without a valid name. Specimens stay where they are: those of
--                  Northern (12), Volta (1) and Western (39) may lie in a new region (to check by coordinates).
--                  The new regions have no bounding box (GADM 4.1 still has the regions of before 2018) and
--                  Northern, Volta and Western keep boxes that cover them: boxes for Ghana are a follow-up.
-- No specimen carries a name that stops being valid here (production, read 2026-12-07; check 0 below stops otherwise).
-- Names are compared letter for letter (binary). The file holds letters outside ASCII: run it with
-- mysql --default-character-set=utf8mb4, once, on staging and then on production; then reload the places.
-- tests/unit/test_audit_cleanup_sql.py reads this file.
set names utf8mb4;

-- 0. Before: specimens under a name that stops being valid. This must return no rows; if it returns any, stop.
select country, adm1, count(*) n from specimen where (country='Bangladesh' and binary adm1 = binary 'Barisal Division') or (country='Bangladesh' and binary adm1 = binary 'Barisal') or (country='Bangladesh' and binary adm1 = binary 'Dhaka Division') or (country='Bangladesh' and binary adm1 = binary 'Khulna Division') or (country='Bangladesh' and binary adm1 = binary 'Rangpur Division') or (country='Bangladesh' and binary adm1 = binary 'Rājshāhi Division') or (country='Bangladesh' and binary adm1 = binary 'Rajshahi') or (country='Bangladesh' and binary adm1 = binary 'Sylhet Division') or (country='Estonia' and binary adm1 = binary 'Tartu') or (country='Estonia' and binary adm1 = binary 'Harju County') or (country='Estonia' and binary adm1 = binary 'Hiiu County') or (country='Estonia' and binary adm1 = binary 'Ida-Viru County') or (country='Estonia' and binary adm1 = binary 'Jarva County') or (country='Estonia' and binary adm1 = binary 'Jogeva County') or (country='Estonia' and binary adm1 = binary 'Laane County') or (country='Estonia' and binary adm1 = binary 'Laane-Viru County') or (country='Estonia' and binary adm1 = binary 'Parnu County') or (country='Estonia' and binary adm1 = binary 'Polva County') or (country='Estonia' and binary adm1 = binary 'Rapla County') or (country='Estonia' and binary adm1 = binary 'Saare County') or (country='Estonia' and binary adm1 = binary 'Tartu County') or (country='Estonia' and binary adm1 = binary 'Valga County') or (country='Estonia' and binary adm1 = binary 'Viljandi County') or (country='Estonia' and binary adm1 = binary 'Voru County') or (country='Guinea-Bissau' and binary adm1 = binary 'Bolama and Bijagos') or (country='Guinea-Bissau' and binary adm1 = binary 'Bolama') group by country, adm1;

-- 1. Backup (the rollback at the end reads it).
create table place_audit_cleanup_bak_20261207 as select * from geolocale where georank='adm1' and parent in ('Bangladesh', 'Estonia', 'Guinea-Bissau', 'Ghana');

-- 2. Bangladesh: each row becomes another name of the valid row.
update geolocale set is_valid=0, valid_name='Barisāl' where georank='adm1' and parent='Bangladesh' and binary name = binary 'Barisal Division';
update geolocale set is_valid=0, valid_name='Barisāl' where georank='adm1' and parent='Bangladesh' and binary name = binary 'Barisal';
update geolocale set is_valid=0, valid_name='Dhaka' where georank='adm1' and parent='Bangladesh' and binary name = binary 'Dhaka Division';
update geolocale set is_valid=0, valid_name='Khulna' where georank='adm1' and parent='Bangladesh' and binary name = binary 'Khulna Division';
update geolocale set is_valid=0, valid_name='Rangpur' where georank='adm1' and parent='Bangladesh' and binary name = binary 'Rangpur Division';
update geolocale set is_valid=0, valid_name='Rājshāhi' where georank='adm1' and parent='Bangladesh' and binary name = binary 'Rājshāhi Division';
update geolocale set is_valid=0, valid_name='Rājshāhi' where georank='adm1' and parent='Bangladesh' and binary name = binary 'Rajshahi';
update geolocale set is_valid=0, valid_name='Sylhet' where georank='adm1' and parent='Bangladesh' and binary name = binary 'Sylhet Division';

-- 3. Estonia: each row becomes another name of the valid row.
update geolocale set is_valid=0, valid_name='Tartumaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Tartu';
update geolocale set is_valid=0, valid_name='Harjumaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Harju County';
update geolocale set is_valid=0, valid_name='Hiiumaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Hiiu County';
update geolocale set is_valid=0, valid_name='Ida-Virumaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Ida-Viru County';
update geolocale set is_valid=0, valid_name='Järvamaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Jarva County';
update geolocale set is_valid=0, valid_name='Jõgevamaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Jogeva County';
update geolocale set is_valid=0, valid_name='Läänemaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Laane County';
update geolocale set is_valid=0, valid_name='Lääne-Virumaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Laane-Viru County';
update geolocale set is_valid=0, valid_name='Pärnumaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Parnu County';
update geolocale set is_valid=0, valid_name='Põlvamaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Polva County';
update geolocale set is_valid=0, valid_name='Raplamaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Rapla County';
update geolocale set is_valid=0, valid_name='Saaremaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Saare County';
update geolocale set is_valid=0, valid_name='Tartumaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Tartu County';
update geolocale set is_valid=0, valid_name='Valgamaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Valga County';
update geolocale set is_valid=0, valid_name='Viljandimaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Viljandi County';
update geolocale set is_valid=0, valid_name='Võrumaa' where georank='adm1' and parent='Estonia' and binary name = binary 'Voru County';

-- 4. Guinea-Bissau: each row becomes another name of the valid row.
update geolocale set is_valid=0, valid_name='Bolama/Bijagós' where georank='adm1' and parent='Guinea-Bissau' and binary name = binary 'Bolama and Bijagos';
update geolocale set is_valid=0, valid_name='Bolama/Bijagós' where georank='adm1' and parent='Guinea-Bissau' and binary name = binary 'Bolama';

-- 5. Ghana: the seven regions of 2018 (the other columns as a sibling row has them).
insert into geolocale (name, georank, is_valid, parent, region, subregion, country, bioregion, alt_bioregion, source)
  select 'Ahafo', 'adm1', 1, parent, region, subregion, country, bioregion, alt_bioregion, 'iso_20261207'
  from geolocale where georank='adm1' and parent='Ghana' and name='Ashanti'
  and not exists (select 1 from geolocale x where x.georank='adm1' and x.parent='Ghana' and x.name='Ahafo');
insert into geolocale (name, georank, is_valid, parent, region, subregion, country, bioregion, alt_bioregion, source)
  select 'Bono', 'adm1', 1, parent, region, subregion, country, bioregion, alt_bioregion, 'iso_20261207'
  from geolocale where georank='adm1' and parent='Ghana' and name='Ashanti'
  and not exists (select 1 from geolocale x where x.georank='adm1' and x.parent='Ghana' and x.name='Bono');
insert into geolocale (name, georank, is_valid, parent, region, subregion, country, bioregion, alt_bioregion, source)
  select 'Bono East', 'adm1', 1, parent, region, subregion, country, bioregion, alt_bioregion, 'iso_20261207'
  from geolocale where georank='adm1' and parent='Ghana' and name='Ashanti'
  and not exists (select 1 from geolocale x where x.georank='adm1' and x.parent='Ghana' and x.name='Bono East');
insert into geolocale (name, georank, is_valid, parent, region, subregion, country, bioregion, alt_bioregion, source)
  select 'North East', 'adm1', 1, parent, region, subregion, country, bioregion, alt_bioregion, 'iso_20261207'
  from geolocale where georank='adm1' and parent='Ghana' and name='Ashanti'
  and not exists (select 1 from geolocale x where x.georank='adm1' and x.parent='Ghana' and x.name='North East');
insert into geolocale (name, georank, is_valid, parent, region, subregion, country, bioregion, alt_bioregion, source)
  select 'Oti', 'adm1', 1, parent, region, subregion, country, bioregion, alt_bioregion, 'iso_20261207'
  from geolocale where georank='adm1' and parent='Ghana' and name='Ashanti'
  and not exists (select 1 from geolocale x where x.georank='adm1' and x.parent='Ghana' and x.name='Oti');
insert into geolocale (name, georank, is_valid, parent, region, subregion, country, bioregion, alt_bioregion, source)
  select 'Savannah', 'adm1', 1, parent, region, subregion, country, bioregion, alt_bioregion, 'iso_20261207'
  from geolocale where georank='adm1' and parent='Ghana' and name='Ashanti'
  and not exists (select 1 from geolocale x where x.georank='adm1' and x.parent='Ghana' and x.name='Savannah');
insert into geolocale (name, georank, is_valid, parent, region, subregion, country, bioregion, alt_bioregion, source)
  select 'Western North', 'adm1', 1, parent, region, subregion, country, bioregion, alt_bioregion, 'iso_20261207'
  from geolocale where georank='adm1' and parent='Ghana' and name='Ashanti'
  and not exists (select 1 from geolocale x where x.georank='adm1' and x.parent='Ghana' and x.name='Western North');

-- 6. Checks.
--    a. Valid adm1s. Expected: Bangladesh 8, Estonia 15, Ghana 16, Guinea-Bissau 9.
select parent, count(*) valid_adm1s from geolocale where georank='adm1' and is_valid=1 and parent in ('Bangladesh', 'Estonia', 'Guinea-Bissau', 'Ghana') group by parent;
--    b. Rows that are not valid and name no valid adm1 of their country. Expected: Ghana, Brong-Ahafo only.
select g.parent, g.name, g.valid_name from geolocale g where g.georank='adm1' and g.is_valid=0 and g.parent in ('Bangladesh', 'Estonia', 'Guinea-Bissau', 'Ghana')
  and not exists (select 1 from geolocale v where v.georank='adm1' and v.is_valid=1 and v.parent=g.parent and binary v.name = binary g.valid_name);
--    c. Two valid rows of one country written alike. Expected: no rows.
select a.parent, a.name, b.name from geolocale a join geolocale b on a.parent=b.parent and a.id<b.id and a.name=b.name
  where a.georank='adm1' and b.georank='adm1' and a.is_valid=1 and b.is_valid=1 and a.parent in ('Bangladesh', 'Estonia', 'Guinea-Bissau', 'Ghana');

-- Rollback (two statements, then reload the places):
--   update geolocale g join place_audit_cleanup_bak_20261207 b on b.id=g.id set g.is_valid=b.is_valid, g.valid_name=b.valid_name;
--   select adm1, count(*) n from specimen where country='Ghana' and adm1 in ('Ahafo', 'Bono', 'Bono East', 'North East', 'Oti', 'Savannah', 'Western North') group by adm1;
--     (must return no rows: a specimen filed under a new region since then would lose its adm1's row; move it first)
--   delete from geolocale where georank='adm1' and parent='Ghana' and source='iso_20261207';
-- then: drop table place_audit_cleanup_bak_20261207;
