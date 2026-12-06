-- be_adm1_gadm_level1.sql: Belgium's adm1s become its three regions, its ten provinces the adm2s.
--
-- Why: Brian Fisher, 2026-12-05: adm0, adm1, adm2 are a place hierarchy, and GADM level 1 (what GBIF shows) decides
-- which level is the adm1. GADM level 1 of Belgium: Bruxelles, Vlaanderen, Wallonie. AntWeb had the ten provinces and
-- two of the regions as valid adm1s. Names as ISO 3166-2 writes them: Vlaams Gewest (new row), and the two rows
-- AntWeb already has (Region de Bruxelles-Capitale, Region wallonne, with their accents).
-- A province stays an adm1-rank row that is not valid, valid_name = its region, source = 'adm2'
-- (GeolocaleMgr.ADM2_SOURCE). Another name of a province (Antwerp, Brabant-Wallon) keeps valid_name = the province:
-- the upload stores the region as adm1 and the province's own name as adm2 (PR #432, which must be live first).
--
-- Names with an accent are matched with "_" for the accented letter (Li_ge, R_gion), so that the file does not depend
-- on the character set of the mysql client. Production's rows were read on 2026-12-06 (31 rows; 27,232 specimens).
-- Run by hand, once, on staging and then on production; then reload the places (technical.do).
-- tests/unit/test_gadm_level1_sql.py reads this file.

-- 0. Before: no row of Belgium may carry the marker yet. This must return no rows; if it returns any, stop.
select name, valid_name from geolocale where georank='adm1' and parent='Belgium' and source='adm2';

-- 1. Backups (the rollback at the end reads them).
create table place_be_gadm1_bak_20261206 as select * from geolocale where georank='adm1' and parent='Belgium';
create table place_be_gadm1_spec_20261206 as select code, adm1, adm2 from specimen where country='Belgium';

-- 2. The Flemish Region is a new valid adm1 (the other columns as a sibling row has them). Flanders becomes a name of it.
insert into geolocale (name, georank, is_valid, parent, region, subregion, country, bioregion, alt_bioregion, source)
  select 'Vlaams Gewest', 'adm1', 1, parent, region, subregion, country, bioregion, alt_bioregion, 'gadm1_20261206'
  from geolocale where georank='adm1' and parent='Belgium' and name='Namur'
  and not exists (select 1 from geolocale x where x.georank='adm1' and x.parent='Belgium' and x.name='Vlaams Gewest');
update geolocale set valid_name='Vlaams Gewest' where georank='adm1' and parent='Belgium' and is_valid=0 and name in ('Flanders');

-- 3. The five Flemish provinces are adm2s of the Flemish Region.
update geolocale set is_valid=0, valid_name='Vlaams Gewest', source='adm2' where georank='adm1' and parent='Belgium' and is_valid=1 and name in
  ('Antwerpen', 'Limburg', 'Oost-Vlaanderen', 'Vlaams-Brabant', 'West-Vlaanderen');

-- 4. The five Walloon provinces are adm2s of the Walloon Region (its name is taken from its own row).
update geolocale u join geolocale r on r.georank='adm1' and r.parent='Belgium' and r.is_valid=1 and r.name like 'R_gion wallonne'
  set u.is_valid=0, u.valid_name=r.name, u.source='adm2'
  where u.georank='adm1' and u.parent='Belgium' and u.is_valid=1 and (u.name in ('Brabant wallon', 'Hainaut', 'Luxembourg', 'Namur') or u.name like 'Li_ge');

-- 5. Specimens under a province, or under another name of one (Brabant-Wallon, 582): adm1 = the region, adm2 = the
--    province's own name.
update specimen s join geolocale g on g.georank='adm1' and g.parent='Belgium' and g.name=s.adm1
  join geolocale u on u.georank='adm1' and u.parent='Belgium' and u.source='adm2' and u.name=if(ifnull(g.source,'')='adm2', g.name, g.valid_name)
  set s.adm2=u.name, s.adm1=u.valid_name where s.country='Belgium';

-- 6. Specimens under another name of a region itself (Brussel Hoofdstedelijk G, 524): the region's own name, as the
--    upload stores it.
update specimen s join geolocale g on g.georank='adm1' and g.parent='Belgium' and g.is_valid=0 and g.name=s.adm1
  join geolocale r on r.georank='adm1' and r.parent='Belgium' and r.is_valid=1 and r.name=g.valid_name
  set s.adm1=r.name where s.country='Belgium';

-- 7. Checks.
--    a. The valid adm1s. Expected: 3 rows (Region de Bruxelles-Capitale, Region wallonne, Vlaams Gewest).
select name, ifnull(source,'') source from geolocale where georank='adm1' and parent='Belgium' and is_valid=1 order by name;
--    b. The adm2 rows of each region. Expected: Vlaams Gewest 5, Region wallonne 5.
select valid_name, count(*) n from geolocale where georank='adm1' and parent='Belgium' and source='adm2' group by valid_name;
--    c. Rows that are not valid and name neither a valid adm1 nor an adm2. Expected: no rows.
select o.name, o.valid_name from geolocale o where o.georank='adm1' and o.parent='Belgium' and o.is_valid=0 and ifnull(o.source,'')<>'adm2'
  and not exists (select 1 from geolocale v where v.georank='adm1' and v.parent='Belgium' and v.name=o.valid_name and (v.is_valid=1 or v.source='adm2'));
--    d. Specimens. Expected on production: Vlaams Gewest 16,457 (all with adm2), Region wallonne 10,217 (all with
--       adm2), Region de Bruxelles-Capitale 547, no adm1 11.
select adm1, count(*) specimens, sum(adm2 is not null and adm2<>'') with_adm2 from specimen where country='Belgium' group by 1 order by 2 desc;
--    e. Their adm2s. Expected: the ten provinces (Limburg 6,575 ... Brabant wallon 596).
select adm1, adm2, count(*) n from specimen where country='Belgium' and adm2 is not null and adm2<>'' group by 1,2 order by 3 desc;

-- Rollback (three statements, then reload the places):
--   update geolocale g join place_be_gadm1_bak_20261206 b on b.id=g.id
--     set g.is_valid=b.is_valid, g.valid_name=b.valid_name, g.source=b.source;
--   delete from geolocale where georank='adm1' and parent='Belgium' and source='gadm1_20261206';
--   update specimen s join place_be_gadm1_spec_20261206 b on b.code=s.code set s.adm1=b.adm1, s.adm2=b.adm2;
-- A specimen uploaded after the change is not in the backup: list them with
--   select code, adm1, adm2 from specimen where country='Belgium' and code not in (select code from place_be_gadm1_spec_20261206);
