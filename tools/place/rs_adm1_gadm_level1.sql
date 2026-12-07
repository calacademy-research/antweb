-- rs_adm1_gadm_level1.sql: Serbia takes GADM level 1 as the adm1: its 24 districts and the city of Beograd.
--
-- Why: Brian Fisher, 2026-12-05/06: adm0, adm1, adm2 are a place hierarchy; GADM level 1 (what GBIF shows) decides
-- which level is the adm1, ISO 3166-2 how names are written. The audit of 2026-12-05 (claude/adm1-hierarchy-audit.md,
-- section C) found Serbia's list mixed: valid were Vojvodina (a province, above the districts), Beograd, four rows
-- with a district's short name that are also municipalities (Bor, Pirot, Raška, Zaječar) and the town Vršac; about
-- 150 municipality rows were not valid and named nothing.
-- Now: the 25 units of GADM 4.1 level 1 are the valid adm1s, written as ISO 3166-2:RS does ("Borski okrug";
-- "Beograd"). Four of them were other names of a municipality row and become the valid row; 20 are new rows.
-- The 144 municipalities AntWeb has a row for are adm2s of their district (GADM 4.1 level 2, read 2026-12-07 with
-- tools/place/adm1_boxes_gadm.py --units SRB): not valid, valid_name = the district, source = 'adm2'
-- (GeolocaleMgr.ADM2_SOURCE). Novi Bečej is GADM's second "Bečej" (Srednje-Banatski); Petrovac na Mlavi its "Petrovac".
-- The transliterated district names (Branichevo, Juzhna Bachka ...) become other names of their district.
-- Vojvodina is no longer valid and names no adm1 (it holds seven districts); Central Serbia and the four rows of
-- Kosovo's districts (Kosovska Mitrovica, Kosovsko Pomoravlje, Pech, Prizren) stay as they are.
-- Production's rows were read on 2026-12-07 (177 rows; 2 specimens: Beograd 1, Vršac 1). PR #432 must be live.
-- The file holds names with letters outside ASCII: run it with a client that reads UTF-8
-- (mysql --default-character-set=utf8mb4), once, on staging and then on production; then reload the places.
-- tests/unit/test_rs_gadm_level1_sql.py reads this file.
set names utf8mb4;

-- 0. Before: no row of Serbia may carry the marker yet. This must return no rows; if it returns any, stop.
select parent, name, valid_name from geolocale where georank='adm1' and parent='Serbia' and source='adm2';
--    And no specimen may sit under a name that becomes another name of a district, or under Vojvodina (step 5 does
--    not move specimens: there were none on 2026-12-07). This must return no rows too; if it returns any, stop.
select adm1, count(*) n from specimen where country='Serbia' and adm1 in ('Branichevo', 'Jablanica', 'Juzhna Bachka', 'Juzhni Banat', 'Kolubara', 'Machva', 'Moravica', 'Nishava', 'Pchinja', 'Podunavlje', 'Pomoravlje', 'Rashka', 'Rasina', 'Severna Bachka', 'Severni Banat', 'Shumadija', 'Srednji Banat', 'Syrmia', 'Toplica', 'Vojvodina', 'Zajechar', 'Zapadna Bachka', 'Zlatibor') group by adm1;

-- 1. Backups (the rollback at the end reads them).
create table place_rs_gadm1_bak_20261207 as select * from geolocale where georank='adm1' and parent='Serbia';
create table place_rs_gadm1_spec_20261207 as select code, country, adm1, adm2 from specimen where country='Serbia';

-- 2. Each unit and its adm1 (the columns take the place table's own character set and collation).
create temporary table gadm1_map as select parent as country, name as unit, name as adm1 from geolocale where 1=0;
create temporary table gadm1_adm1 as select parent as country, name as adm1 from geolocale where 1=0;
insert into gadm1_map (country, unit, adm1) values
  ('Serbia', 'Bor', 'Borski okrug'),
  ('Serbia', 'Kladovo', 'Borski okrug'),
  ('Serbia', 'Majdanpek', 'Borski okrug'),
  ('Serbia', 'Negotin', 'Borski okrug'),
  ('Serbia', 'Golubac', 'Braničevski okrug'),
  ('Serbia', 'Kučevo', 'Braničevski okrug'),
  ('Serbia', 'Malo Crniće', 'Braničevski okrug'),
  ('Serbia', 'Petrovac na Mlavi', 'Braničevski okrug'),
  ('Serbia', 'Požarevac', 'Braničevski okrug'),
  ('Serbia', 'Veliko Gradište', 'Braničevski okrug'),
  ('Serbia', 'Žabari', 'Braničevski okrug'),
  ('Serbia', 'Žagubica', 'Braničevski okrug'),
  ('Serbia', 'Bojnik', 'Jablanički okrug'),
  ('Serbia', 'Crna Trava', 'Jablanički okrug'),
  ('Serbia', 'Lebane', 'Jablanički okrug'),
  ('Serbia', 'Leskovac', 'Jablanički okrug'),
  ('Serbia', 'Medveđa', 'Jablanički okrug'),
  ('Serbia', 'Vlasotince', 'Jablanički okrug'),
  ('Serbia', 'Alibunar', 'Južnobanatski okrug'),
  ('Serbia', 'Bela Crkva', 'Južnobanatski okrug'),
  ('Serbia', 'Kovačica', 'Južnobanatski okrug'),
  ('Serbia', 'Kovin', 'Južnobanatski okrug'),
  ('Serbia', 'Opovo', 'Južnobanatski okrug'),
  ('Serbia', 'Pančevo', 'Južnobanatski okrug'),
  ('Serbia', 'Plandište', 'Južnobanatski okrug'),
  ('Serbia', 'Vršac', 'Južnobanatski okrug'),
  ('Serbia', 'Bač', 'Južnobački okrug'),
  ('Serbia', 'Bačka Palanka', 'Južnobački okrug'),
  ('Serbia', 'Bački Petrovac', 'Južnobački okrug'),
  ('Serbia', 'Beočin', 'Južnobački okrug'),
  ('Serbia', 'Bečej', 'Južnobački okrug'),
  ('Serbia', 'Novi Sad', 'Južnobački okrug'),
  ('Serbia', 'Srbobran', 'Južnobački okrug'),
  ('Serbia', 'Sremski Karlovci', 'Južnobački okrug'),
  ('Serbia', 'Temerin', 'Južnobački okrug'),
  ('Serbia', 'Titel', 'Južnobački okrug'),
  ('Serbia', 'Vrbas', 'Južnobački okrug'),
  ('Serbia', 'Žabalj', 'Južnobački okrug'),
  ('Serbia', 'Lajkovac', 'Kolubarski okrug'),
  ('Serbia', 'Ljig', 'Kolubarski okrug'),
  ('Serbia', 'Mionica', 'Kolubarski okrug'),
  ('Serbia', 'Osečina', 'Kolubarski okrug'),
  ('Serbia', 'Ub', 'Kolubarski okrug'),
  ('Serbia', 'Valjevo', 'Kolubarski okrug'),
  ('Serbia', 'Bogatić', 'Mačvanski okrug'),
  ('Serbia', 'Koceljeva', 'Mačvanski okrug'),
  ('Serbia', 'Krupanj', 'Mačvanski okrug'),
  ('Serbia', 'Ljubovija', 'Mačvanski okrug'),
  ('Serbia', 'Loznica', 'Mačvanski okrug'),
  ('Serbia', 'Mali Zvornik', 'Mačvanski okrug'),
  ('Serbia', 'Vladimirci', 'Mačvanski okrug'),
  ('Serbia', 'Šabac', 'Mačvanski okrug'),
  ('Serbia', 'Gornji Milanovac', 'Moravički okrug'),
  ('Serbia', 'Ivanjica', 'Moravički okrug'),
  ('Serbia', 'Lučani', 'Moravički okrug'),
  ('Serbia', 'Čačak', 'Moravički okrug'),
  ('Serbia', 'Aleksinac', 'Nišavski okrug'),
  ('Serbia', 'Doljevac', 'Nišavski okrug'),
  ('Serbia', 'Gadžin Han', 'Nišavski okrug'),
  ('Serbia', 'Merošina', 'Nišavski okrug'),
  ('Serbia', 'Niš', 'Nišavski okrug'),
  ('Serbia', 'Ražanj', 'Nišavski okrug'),
  ('Serbia', 'Svrljig', 'Nišavski okrug'),
  ('Serbia', 'Babušnica', 'Pirotski okrug'),
  ('Serbia', 'Bela Palanka', 'Pirotski okrug'),
  ('Serbia', 'Dimitrovgrad', 'Pirotski okrug'),
  ('Serbia', 'Pirot', 'Pirotski okrug'),
  ('Serbia', 'Smederevo', 'Podunavski okrug'),
  ('Serbia', 'Smederevska Palanka', 'Podunavski okrug'),
  ('Serbia', 'Velika Plana', 'Podunavski okrug'),
  ('Serbia', 'Despotovac', 'Pomoravski okrug'),
  ('Serbia', 'Jagodina', 'Pomoravski okrug'),
  ('Serbia', 'Paraćin', 'Pomoravski okrug'),
  ('Serbia', 'Rekovac', 'Pomoravski okrug'),
  ('Serbia', 'Svilajnac', 'Pomoravski okrug'),
  ('Serbia', 'Ćuprija', 'Pomoravski okrug'),
  ('Serbia', 'Bosilegrad', 'Pčinjski okrug'),
  ('Serbia', 'Bujanovac', 'Pčinjski okrug'),
  ('Serbia', 'Preševo', 'Pčinjski okrug'),
  ('Serbia', 'Surdulica', 'Pčinjski okrug'),
  ('Serbia', 'Trgovište', 'Pčinjski okrug'),
  ('Serbia', 'Vladičin Han', 'Pčinjski okrug'),
  ('Serbia', 'Vranje', 'Pčinjski okrug'),
  ('Serbia', 'Aleksandrovac', 'Rasinski okrug'),
  ('Serbia', 'Brus', 'Rasinski okrug'),
  ('Serbia', 'Kruševac', 'Rasinski okrug'),
  ('Serbia', 'Trstenik', 'Rasinski okrug'),
  ('Serbia', 'Varvarin', 'Rasinski okrug'),
  ('Serbia', 'Ćićevac', 'Rasinski okrug'),
  ('Serbia', 'Kraljevo', 'Raški okrug'),
  ('Serbia', 'Novi Pazar', 'Raški okrug'),
  ('Serbia', 'Raška', 'Raški okrug'),
  ('Serbia', 'Tutin', 'Raški okrug'),
  ('Serbia', 'Vrnjačka Banja', 'Raški okrug'),
  ('Serbia', 'Ada', 'Severnobanatski okrug'),
  ('Serbia', 'Kanjiža', 'Severnobanatski okrug'),
  ('Serbia', 'Kikinda', 'Severnobanatski okrug'),
  ('Serbia', 'Novi Kneževac', 'Severnobanatski okrug'),
  ('Serbia', 'Senta', 'Severnobanatski okrug'),
  ('Serbia', 'Čoka', 'Severnobanatski okrug'),
  ('Serbia', 'Bačka Topola', 'Severnobački okrug'),
  ('Serbia', 'Mali Iđoš', 'Severnobački okrug'),
  ('Serbia', 'Subotica', 'Severnobački okrug'),
  ('Serbia', 'Nova Crnja', 'Srednjebanatski okrug'),
  ('Serbia', 'Novi Bečej', 'Srednjebanatski okrug'),
  ('Serbia', 'Sečanj', 'Srednjebanatski okrug'),
  ('Serbia', 'Zrenjanin', 'Srednjebanatski okrug'),
  ('Serbia', 'Žitište', 'Srednjebanatski okrug'),
  ('Serbia', 'Inđija', 'Sremski okrug'),
  ('Serbia', 'Irig', 'Sremski okrug'),
  ('Serbia', 'Pećinci', 'Sremski okrug'),
  ('Serbia', 'Ruma', 'Sremski okrug'),
  ('Serbia', 'Sremska Mitrovica', 'Sremski okrug'),
  ('Serbia', 'Stara Pazova', 'Sremski okrug'),
  ('Serbia', 'Šid', 'Sremski okrug'),
  ('Serbia', 'Blace', 'Toplički okrug'),
  ('Serbia', 'Kuršumlija', 'Toplički okrug'),
  ('Serbia', 'Prokuplje', 'Toplički okrug'),
  ('Serbia', 'Žitorađa', 'Toplički okrug'),
  ('Serbia', 'Boljevac', 'Zaječarski okrug'),
  ('Serbia', 'Knjaževac', 'Zaječarski okrug'),
  ('Serbia', 'Sokobanja', 'Zaječarski okrug'),
  ('Serbia', 'Zaječar', 'Zaječarski okrug'),
  ('Serbia', 'Apatin', 'Zapadnobački okrug'),
  ('Serbia', 'Kula', 'Zapadnobački okrug'),
  ('Serbia', 'Odžaci', 'Zapadnobački okrug'),
  ('Serbia', 'Sombor', 'Zapadnobački okrug'),
  ('Serbia', 'Arilje', 'Zlatiborski okrug'),
  ('Serbia', 'Bajina Bašta', 'Zlatiborski okrug'),
  ('Serbia', 'Kosjerić', 'Zlatiborski okrug'),
  ('Serbia', 'Nova Varoš', 'Zlatiborski okrug'),
  ('Serbia', 'Požega', 'Zlatiborski okrug'),
  ('Serbia', 'Priboj', 'Zlatiborski okrug'),
  ('Serbia', 'Prijepolje', 'Zlatiborski okrug'),
  ('Serbia', 'Sjenica', 'Zlatiborski okrug'),
  ('Serbia', 'Užice', 'Zlatiborski okrug'),
  ('Serbia', 'Čajetina', 'Zlatiborski okrug'),
  ('Serbia', 'Aranđelovac', 'Šumadijski okrug'),
  ('Serbia', 'Batočina', 'Šumadijski okrug'),
  ('Serbia', 'Knić', 'Šumadijski okrug'),
  ('Serbia', 'Kragujevac', 'Šumadijski okrug'),
  ('Serbia', 'Lapovo', 'Šumadijski okrug'),
  ('Serbia', 'Rača', 'Šumadijski okrug'),
  ('Serbia', 'Topola', 'Šumadijski okrug');
insert into gadm1_adm1 (country, adm1) values
  ('Serbia', 'Beograd'),
  ('Serbia', 'Borski okrug'),
  ('Serbia', 'Braničevski okrug'),
  ('Serbia', 'Jablanički okrug'),
  ('Serbia', 'Južnobanatski okrug'),
  ('Serbia', 'Južnobački okrug'),
  ('Serbia', 'Kolubarski okrug'),
  ('Serbia', 'Mačvanski okrug'),
  ('Serbia', 'Moravički okrug'),
  ('Serbia', 'Nišavski okrug'),
  ('Serbia', 'Pirotski okrug'),
  ('Serbia', 'Podunavski okrug'),
  ('Serbia', 'Pomoravski okrug'),
  ('Serbia', 'Pčinjski okrug'),
  ('Serbia', 'Rasinski okrug'),
  ('Serbia', 'Raški okrug'),
  ('Serbia', 'Severnobanatski okrug'),
  ('Serbia', 'Severnobački okrug'),
  ('Serbia', 'Srednjebanatski okrug'),
  ('Serbia', 'Sremski okrug'),
  ('Serbia', 'Toplički okrug'),
  ('Serbia', 'Zaječarski okrug'),
  ('Serbia', 'Zapadnobački okrug'),
  ('Serbia', 'Zlatiborski okrug'),
  ('Serbia', 'Šumadijski okrug');

-- 3. The adm1s. A row that has the name already becomes the valid adm1 (binary comparison); the others are new
--    rows, their other columns as the country's first valid row has them.
update geolocale g join gadm1_adm1 d on g.parent=d.country and binary g.name = binary d.adm1
  set g.is_valid=1, g.valid_name=null where g.georank='adm1';
insert into geolocale (name, georank, is_valid, parent, region, subregion, country, bioregion, alt_bioregion, source)
  select d.adm1, 'adm1', 1, s.parent, s.region, s.subregion, s.country, s.bioregion, s.alt_bioregion, 'gadm1_20261207'
  from gadm1_adm1 d
  join (select parent, min(id) id from geolocale where georank='adm1' and is_valid=1 group by parent) f on f.parent=d.country
  join geolocale s on s.id=f.id
  where not exists (select 1 from geolocale y where y.georank='adm1' and y.parent=d.country and binary y.name = binary d.adm1);

-- 4. The units are adm2s of their adm1 (valid or not: Serbia's municipality rows were mostly not valid).
update geolocale g join gadm1_map m on g.parent=m.country and binary g.name = binary m.unit
  set g.is_valid=0, g.valid_name=m.adm1, g.source='adm2' where g.georank='adm1';

-- 5. Old rows: the transliterated district names name their district; Vojvodina is not an adm1.
update geolocale set valid_name='Braničevski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Branichevo';
update geolocale set valid_name='Jablanički okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Jablanica';
update geolocale set valid_name='Južnobački okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Juzhna Bachka';
update geolocale set valid_name='Južnobanatski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Juzhni Banat';
update geolocale set valid_name='Kolubarski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Kolubara';
update geolocale set valid_name='Mačvanski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Machva';
update geolocale set valid_name='Moravički okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Moravica';
update geolocale set valid_name='Nišavski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Nishava';
update geolocale set valid_name='Pčinjski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Pchinja';
update geolocale set valid_name='Podunavski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Podunavlje';
update geolocale set valid_name='Pomoravski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Pomoravlje';
update geolocale set valid_name='Raški okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Rashka';
update geolocale set valid_name='Rasinski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Rasina';
update geolocale set valid_name='Severnobački okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Severna Bachka';
update geolocale set valid_name='Severnobanatski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Severni Banat';
update geolocale set valid_name='Šumadijski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Shumadija';
update geolocale set valid_name='Srednjebanatski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Srednji Banat';
update geolocale set valid_name='Sremski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Syrmia';
update geolocale set valid_name='Toplički okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Toplica';
update geolocale set valid_name='Zaječarski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Zajechar';
update geolocale set valid_name='Zapadnobački okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Zapadna Bachka';
update geolocale set valid_name='Zlatiborski okrug' where georank='adm1' and parent='Serbia' and is_valid=0 and ifnull(source,'')<>'adm2' and binary name = binary 'Zlatibor';
update geolocale set is_valid=0, valid_name=null where georank='adm1' and parent='Serbia' and binary name = binary 'Vojvodina';

-- 6. Specimens under a unit, or under another name of one: adm1 = the unit's adm1, adm2 = the unit's own name.
--    The specimen's adm1 is matched as the site matches it (the column's collation, not binary), the same statement
--    as in six_adm1_gadm_level1.sql; Serbia has two specimens.
--    (Brian Fisher, 2026-12-06: the unit in the Adm1 column is the adm2 whatever the file's adm2 holds).
update specimen s join geolocale g on g.georank='adm1' and g.parent=s.country and g.name=s.adm1
  join geolocale u on u.georank='adm1' and u.parent=s.country and u.source='adm2' and binary u.name = binary if(ifnull(g.source,'')='adm2', g.name, g.valid_name)
  set s.adm2=u.name, s.adm1=u.valid_name where s.country='Serbia' and (g.is_valid=0);

-- 7. Checks.
--    a. The valid adm1s. Expected: 25.
select parent, count(*) valid_adm1s from geolocale where georank='adm1' and parent='Serbia' and is_valid=1 group by parent;
--    b. Valid rows that are not one of the adm1s of this file. Expected: no rows.
select g.parent, g.name from geolocale g where g.georank='adm1' and g.parent='Serbia' and g.is_valid=1
  and not exists (select 1 from gadm1_adm1 d where d.country=g.parent and binary d.adm1 = binary g.name);
--    c. The adm2 rows. Expected: 144.
select count(*) adm2_rows from geolocale where georank='adm1' and parent='Serbia' and source='adm2';
--    d. Rows that are not valid and name no valid adm1 or adm2. Expected: Central Serbia, Kosovska Mitrovica,
--       Kosovsko Pomoravlje, Pech, Prizren, Vojvodina.
select g.name, g.valid_name from geolocale g where g.georank='adm1' and g.parent='Serbia' and g.is_valid=0 and ifnull(g.source,'')<>'adm2'
  and not exists (select 1 from geolocale v where v.georank='adm1' and v.parent='Serbia' and (v.is_valid=1 or v.source='adm2') and binary v.name = binary g.valid_name);
--    e. Specimens. Expected on production: Beograd 1 (no adm2), Južnobanatski okrug 1 (adm2 Vršac).
select adm1, adm2, count(*) n from specimen where country='Serbia' group by adm1, adm2;

-- Rollback (three statements IN THIS ORDER, then reload the places; the first reads the adm2 marker the second removes):
--   update specimen s join place_rs_gadm1_spec_20261207 b on b.code=s.code set s.adm1=b.adm1, s.adm2=b.adm2
--     where s.adm1 <> b.adm1 and exists (select 1 from geolocale u where u.georank='adm1' and u.parent='Serbia'
--       and u.source='adm2' and binary u.name = binary s.adm2 and binary u.valid_name = binary s.adm1);
--     (only the specimens step 6 moved and nobody changed since: adm1 a district, adm2 one of its units)
--   update geolocale g join place_rs_gadm1_bak_20261207 b on b.id=g.id
--     set g.is_valid=b.is_valid, g.valid_name=b.valid_name, g.source=b.source;
--   delete from geolocale where georank='adm1' and parent='Serbia' and source='gadm1_20261207';
-- then: drop table place_rs_gadm1_bak_20261207; drop table place_rs_gadm1_spec_20261207;
--
-- Afterwards, the districts' bounding boxes (the new rows have none):
--   python3 tools/place/adm1_boxes_gadm.py --countries Serbia --date 20261207rs > adm1_boxes_rs.sql, and run that file.
