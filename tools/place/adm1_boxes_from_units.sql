-- adm1_boxes_from_units.sql: the box of an adm1 that got its units on 2026-12-06 is the box around its units' boxes.
--
-- Why: the daily box check of 2026-12-06 listed Region wallonne (Belgium), 7,572 of 10,202 specimens outside its
-- box: the row kept the small box it had before the five Walloon provinces became its adm2s
-- (be_adm1_gadm_level1.sql). With that box the upload report would tell curators to change correct coordinates.
-- A new adm1 row (Vlaams Gewest, the rows of six_adm1_gadm_level1.sql) has no box at all and is not checked.
-- This file writes bounding_box_fixed (left, bottom, right, top; the upload reads it before bounding_box) of each
-- valid adm1 of Belgium and of the six countries from the boxes of its adm2 rows. Fiji and the United Kingdom are
-- left out: their adm1 rows had boxes of their own and the check does not list them (Fiji's cross the date line).
-- Run by hand after the country's own file, once, on staging and then on production; then reload the places.
-- tests/unit/test_six_gadm_level1_sql.py reads this file.

-- 1. Backup (the rollback at the end reads it).
create table place_adm1_box_bak_20261206 as select id, parent, name, bounding_box, bounding_box_fixed from geolocale
  where georank='adm1' and is_valid=1 and parent in ('Azerbaijan', 'Belgium', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia');

-- 2. The box around the units' boxes, only when every unit of the adm1 has a box of four numbers (none 0, left of
--    right). With a box missing the result would be too small and would flag correct specimens (staging, 2026-12-06:
--    Malta's and Kosovo's units mostly have none): a new adm1 row then gets no box (not checked), an older row keeps
--    the box it had.
update geolocale a join (
    select parent, valid_name, count(*) units, count(b) boxes,
      min(cast(substring_index(b, ',', 1) as decimal(12,6))) l,
      min(cast(substring_index(substring_index(b, ',', 2), ',', -1) as decimal(12,6))) bo,
      max(cast(substring_index(substring_index(b, ',', 3), ',', -1) as decimal(12,6))) r,
      max(cast(substring_index(b, ',', -1) as decimal(12,6))) t
    from (select parent, valid_name, case when box regexp '^ *-?[0-9.]+ *, *-?[0-9.]+ *, *-?[0-9.]+ *, *-?[0-9.]+ *$'
                 and box not regexp '(^|, *)-?0(\\.0*)? *(,|$)' then box end b
          from (select parent, valid_name, coalesce(nullif(trim(bounding_box_fixed), ''), nullif(trim(bounding_box), '')) box
                from geolocale where georank='adm1' and source='adm2'
                and parent in ('Azerbaijan', 'Belgium', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia')) y) x
    group by parent, valid_name) u on a.parent=u.parent and binary a.name = binary u.valid_name
  set a.bounding_box_fixed = case when u.units = u.boxes and u.l < u.r and u.bo < u.t then concat(u.l, ', ', u.bo, ', ', u.r, ', ', u.t)
                                  when a.source = 'gadm1_20261206' then null else a.bounding_box_fixed end
  where a.georank='adm1' and a.is_valid=1;

-- 3. Checks.
--    a. The adm1s and their boxes. Expected: a box lies inside its country (Belgium: about 2.5 to 6.4 east, 49.5 to
--       51.5 north); an adm1 with a unit that has no box shows NULL or the box it had.
select a.parent, a.name, a.bounding_box_fixed, (select count(*) from geolocale u where u.georank='adm1' and u.parent=a.parent and u.source='adm2' and binary u.valid_name = binary a.name) units
  from geolocale a where a.georank='adm1' and a.is_valid=1 and a.parent in ('Azerbaijan', 'Belgium', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia') order by 1, 2;
--    b. Specimens outside their adm1's new box (with the upload's 0.2 degree grace). Expected: few or none per adm1.
select s.country, s.adm1, count(*) specimens, sum(not (s.decimal_longitude between l - 0.2 and r + 0.2 and s.decimal_latitude between bo - 0.2 and t + 0.2)) outside
  from specimen s join (select parent, name,
      cast(substring_index(bounding_box_fixed, ',', 1) as decimal(12,6)) l,
      cast(substring_index(substring_index(bounding_box_fixed, ',', 2), ',', -1) as decimal(12,6)) bo,
      cast(substring_index(substring_index(bounding_box_fixed, ',', 3), ',', -1) as decimal(12,6)) r,
      cast(substring_index(bounding_box_fixed, ',', -1) as decimal(12,6)) t
    from geolocale where georank='adm1' and is_valid=1 and bounding_box_fixed is not null
      and parent in ('Azerbaijan', 'Belgium', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia')) a
    on a.parent=s.country and binary a.name = binary s.adm1
  where s.decimal_latitude is not null and s.decimal_longitude is not null group by 1, 2 order by 1, 2;

-- Rollback (one statement, then reload the places):
--   update geolocale g join place_adm1_box_bak_20261206 b on b.id=g.id set g.bounding_box_fixed=b.bounding_box_fixed;
