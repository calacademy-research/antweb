-- uk_adm2_other_names.sql: five other names of United Kingdom counties and districts name their county again.
--
-- Why: uk_adm1_hierarchy.sql (2026-12-06) pointed them at the nation, so that the upload stored "Durham" as its own
-- adm2 beside "Durham, County" (review of #430). With PR #432 another name of an adm2 keeps valid_name = the adm2,
-- and the upload stores the adm2's own name. Production had no specimen under these names on 2026-12-06 (the
-- specimen statement is for staging and for a specimen uploaded since).
-- Run by hand, once, on staging and then on production, after PR #432 is live; then reload the places.
-- The rows as they were before 2026-12-06 are in place_uk_hier_bak_20261206.

update geolocale set valid_name='Durham, County' where georank='adm1' and parent='United Kingdom' and is_valid=0 and source='adm2' and name in ('Durham');
update geolocale set valid_name='Belfast City' where georank='adm1' and parent='United Kingdom' and is_valid=0 and source='adm2' and name in ('Belfast');
update geolocale set valid_name='Mid-Ulster' where georank='adm1' and parent='United Kingdom' and is_valid=0 and source='adm2' and name in ('Mid Ulster');
update geolocale set valid_name='Vale of Glamorgan, The' where georank='adm1' and parent='United Kingdom' and is_valid=0 and source='adm2' and name in ('Vale of Glamorgan');
update geolocale set valid_name='Armagh City, Banbridge and Craigavon' where georank='adm1' and parent='United Kingdom' and is_valid=0 and source='adm2' and name in ('Armagh, Banbridge and Craigavon');

-- A specimen stored with one of the five names as its adm2 gets the county's own name.
update specimen s join geolocale o on o.georank='adm1' and o.parent='United Kingdom' and o.source='adm2' and o.name=s.adm2
  join geolocale c on c.georank='adm1' and c.parent='United Kingdom' and c.source='adm2' and c.name=o.valid_name
  set s.adm2=c.name where s.country='United Kingdom';

-- Checks. Expected: the five rows, each naming its county; then no rows (no specimen under the five names).
select name, valid_name from geolocale where georank='adm1' and parent='United Kingdom' and source='adm2'
  and valid_name not in ('England', 'Scotland', 'Wales', 'Northern Ireland') order by name;
select adm1, adm2, count(*) n from specimen where country='United Kingdom' and adm2 in
  ('Durham', 'Belfast', 'Mid Ulster', 'Vale of Glamorgan', 'Armagh, Banbridge and Craigavon') group by 1,2;

-- Rollback (then reload the places): each row named its nation before.
--   update geolocale set valid_name='England' where georank='adm1' and parent='United Kingdom' and source='adm2' and name in ('Durham');
--   update geolocale set valid_name='Northern Ireland' where georank='adm1' and parent='United Kingdom' and source='adm2' and name in ('Belfast', 'Mid Ulster', 'Armagh, Banbridge and Craigavon');
--   update geolocale set valid_name='Wales' where georank='adm1' and parent='United Kingdom' and source='adm2' and name in ('Vale of Glamorgan');
