-- An index on specimen.adm1 for the box of place names of Advanced Search (Brian Fisher, 31 Dec 2026, D-763).
--
-- The box searches each name as a country, an island country, an adm1 or an adm2 (AdvancedSearch.placesCondition):
--   (sp.country in (...) or sp.island_country in (...) or sp.adm1 in (...) or sp.adm2 in (...))
-- MySQL answers such a condition from indexes only when each of the four columns starts an index. country
-- (country_adm1_idx), island_country (island_country_idx) and adm2 (county_idx) did; adm1 was only the second column of
-- country_adm1_idx. So every query of such a search read the whole table: production 31 Dec 2026, 883,873 specimens,
-- 1.7 s for one count of Mayotte's 1,801 specimens, 29 s for View images of Comoros and Mayotte (about 15 queries).
-- With this index the plan is an index merge of the four indexes: the same search 5.4 s, its specimen list 0.3 s
-- instead of 5.7 s.
--
-- DONE BY HAND, online (the table stays readable and writable), with Brian's yes of 31 Dec 2026 14:09 PT:
--   staging    31 Dec 2026 16:23 PT (212 s, during a full test run)
--   production 31 Dec 2026 16:30 PT (4 s)
-- This file is the record, and the way to add it to a new database. It refuses to run twice ("Duplicate key name").
--
-- Check after: show index from specimen where Key_name = 'adm1_idx';
-- Rollback (online as well): alter table specimen drop index adm1_idx, algorithm=inplace, lock=none;
-- Documented in docs/data-model.md (table specimen). Test: search.PlacesBoxIndexDbTest.

-- wait at most 60 s for the metadata lock (a long query or transaction on specimen): then stop, nothing changed
set session lock_wait_timeout = 60;

alter table specimen
  add index adm1_idx (adm1),
  algorithm=inplace, lock=none;
