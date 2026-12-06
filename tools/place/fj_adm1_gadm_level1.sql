-- fj_adm1_gadm_level1.sql: Fiji's adm1s become its four divisions (and Rotuma), its fourteen provinces the adm2s.
--
-- Why: Brian Fisher, 2026-12-05: GADM level 1 (what GBIF shows) decides which level is the adm1. GADM level 1 of
-- Fiji: Central, Eastern, Northern, Western, Rotuma (ISO 3166-2 the same). AntWeb had the provinces and Rotuma as
-- valid adm1s and the divisions as rows that were not valid.
-- A province stays an adm1-rank row that is not valid, valid_name = its division, source = 'adm2'
-- (GeolocaleMgr.ADM2_SOURCE). Another name of a province keeps valid_name = the province (PR #432 must be live first).
-- Brian Fisher, 2026-12-06: a specimen with a province in adm1 and a finer district in adm2 (Kadavu / Tavuki, 1,152
-- specimens) is stored as division / province; the district text stays in the backup table.
--
-- Old rows that named nothing (production, 2026-12-06) get a meaning here, by where the place lies:
--   Naitaisri -> Naitasiri and Sera -> Serua (misspellings), Navosa -> Nadroga and Navosa, Vuda, Vunda and Yasawa
--   -> Ba, Wainikeli and Taveuni -> Cakaudrove, Cicia -> Lau, Ovalau -> Lomaiviti (districts and islands inside one
--   province); Western Division -> Western and Vanua Levu -> Northern (names of an adm1: no adm2).
--   Viti Levu is left as it is: the island lies in two divisions (43 specimens keep adm1 Viti Levu).
-- Run by hand, once, on staging and then on production; then reload the places (technical.do).
-- tests/unit/test_gadm_level1_sql.py reads this file.

-- 0. Before: no row of Fiji may carry the marker yet. This must return no rows; if it returns any, stop.
select name, valid_name from geolocale where georank='adm1' and parent='Fiji' and source='adm2';

-- 1. Backups (the rollback at the end reads them).
create table place_fj_gadm1_bak_20261206 as select * from geolocale where georank='adm1' and parent='Fiji';
create table place_fj_gadm1_spec_20261206 as select code, adm1, adm2 from specimen where country='Fiji';

-- 2. The four divisions are valid adm1s (Rotuma already is).
update geolocale set is_valid=1, valid_name=null where georank='adm1' and parent='Fiji' and name in ('Central', 'Eastern', 'Northern', 'Western');

-- 3. The provinces are adm2s of their division.
update geolocale set is_valid=0, valid_name='Central', source='adm2' where georank='adm1' and parent='Fiji' and is_valid=1 and name in
  ('Naitasiri', 'Namosi', 'Rewa', 'Serua', 'Tailevu');
update geolocale set is_valid=0, valid_name='Eastern', source='adm2' where georank='adm1' and parent='Fiji' and is_valid=1 and name in
  ('Kadavu', 'Lau', 'Lomaiviti');
update geolocale set is_valid=0, valid_name='Northern', source='adm2' where georank='adm1' and parent='Fiji' and is_valid=1 and name in
  ('Bua', 'Cakaudrove', 'Macuata');
update geolocale set is_valid=0, valid_name='Western', source='adm2' where georank='adm1' and parent='Fiji' and is_valid=1 and name in
  ('Ba', 'Nadroga and Navosa', 'Ra');

-- 4. Old rows that named nothing: other names of a province, or of a division.
update geolocale set valid_name='Naitasiri' where georank='adm1' and parent='Fiji' and is_valid=0 and name in ('Naitaisri');
update geolocale set valid_name='Serua' where georank='adm1' and parent='Fiji' and is_valid=0 and name in ('Sera');
update geolocale set valid_name='Nadroga and Navosa' where georank='adm1' and parent='Fiji' and is_valid=0 and name in ('Navosa');
update geolocale set valid_name='Ba' where georank='adm1' and parent='Fiji' and is_valid=0 and name in ('Vuda', 'Vunda', 'Yasawa');
update geolocale set valid_name='Cakaudrove' where georank='adm1' and parent='Fiji' and is_valid=0 and name in ('Wainikeli', 'Taveuni');
update geolocale set valid_name='Lau' where georank='adm1' and parent='Fiji' and is_valid=0 and name in ('Cicia');
update geolocale set valid_name='Lomaiviti' where georank='adm1' and parent='Fiji' and is_valid=0 and name in ('Ovalau');
update geolocale set valid_name='Western' where georank='adm1' and parent='Fiji' and is_valid=0 and name in ('Western Division');
update geolocale set valid_name='Northern' where georank='adm1' and parent='Fiji' and is_valid=0 and name in ('Vanua Levu');

-- 5. Specimens under a province, or under another name of one: adm1 = the division, adm2 = the province's own name
--    (it replaces a finer district in adm2).
update specimen s join geolocale g on g.georank='adm1' and g.parent='Fiji' and g.name=s.adm1
  join geolocale u on u.georank='adm1' and u.parent='Fiji' and u.source='adm2' and u.name=if(ifnull(g.source,'')='adm2', g.name, g.valid_name)
  set s.adm2=u.name, s.adm1=u.valid_name where s.country='Fiji';

-- 6. Specimens under another name of a division itself (Western Division, Vanua Levu): the division's own name.
update specimen s join geolocale g on g.georank='adm1' and g.parent='Fiji' and g.is_valid=0 and g.name=s.adm1
  join geolocale r on r.georank='adm1' and r.parent='Fiji' and r.is_valid=1 and r.name=g.valid_name
  set s.adm1=r.name where s.country='Fiji';

-- 7. Checks.
--    a. The valid adm1s. Expected: 5 rows (Central, Eastern, Northern, Rotuma, Western).
select name, ifnull(source,'') source from geolocale where georank='adm1' and parent='Fiji' and is_valid=1 order by name;
--    b. The adm2 rows of each division. Expected: Central 5, Eastern 3, Northern 3, Western 3.
select valid_name, count(*) n from geolocale where georank='adm1' and parent='Fiji' and source='adm2' group by valid_name;
--    c. Rows that are not valid and name neither a valid adm1 nor an adm2. Expected: Viti Levu, and no other.
select o.name, o.valid_name from geolocale o where o.georank='adm1' and o.parent='Fiji' and o.is_valid=0 and ifnull(o.source,'')<>'adm2'
  and not exists (select 1 from geolocale v where v.georank='adm1' and v.parent='Fiji' and v.name=o.valid_name and (v.is_valid=1 or v.source='adm2'));
--    d. Specimens. Expected on production: Eastern 4,177, Central 3,414, Northern 3,234, Western 3,220, no adm1 77,
--       Viti Levu 43, Rotuma 1.
select adm1, count(*) specimens, sum(adm2 is not null and adm2<>'') with_adm2 from specimen where country='Fiji' group by 1 order by 2 desc;
--    e. Their adm2s. Expected: the fourteen provinces only (Ba 2,529, Cakaudrove 2,415, Lomaiviti 2,169, ...).
select adm1, adm2, count(*) n from specimen where country='Fiji' and adm2 is not null and adm2<>'' group by 1,2 order by 3 desc;

-- Rollback (two statements, then reload the places):
--   update geolocale g join place_fj_gadm1_bak_20261206 b on b.id=g.id
--     set g.is_valid=b.is_valid, g.valid_name=b.valid_name, g.source=b.source;
--   update specimen s join place_fj_gadm1_spec_20261206 b on b.code=s.code set s.adm1=b.adm1, s.adm2=b.adm2;
-- A specimen uploaded after the change is not in the backup: list them with
--   select code, adm1, adm2 from specimen where country='Fiji' and code not in (select code from place_fj_gadm1_spec_20261206);
