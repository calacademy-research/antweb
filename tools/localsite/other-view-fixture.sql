-- Species with only another view of the ant, for the local test site (its seed.py has none).
--   casent0900011  Mystrium zzventral (morphospecies), one ventral image and a label
--   casent0900012  Mystrium zzfield (morphospecies), one field image
-- Load after the seed (it can be loaded again):
--   tools/localsite/run.sh --name NAME mysql < tools/localsite/other-view-fixture.sql
-- Used by tests/e2e/test_browser.py::test_compare_images_shows_another_view_for_a_species_without_head_profile_or_dorsal,
-- which skips on a site without such species.
delete from image where image_of_id in ('casent0900011', 'casent0900012');
delete from specimen where code in ('casent0900011', 'casent0900012');
delete from taxon where taxon_name in ('amblyoponinaemystrium zzventral', 'amblyoponinaemystrium zzfield');
drop temporary table if exists other_view_taxon;
create temporary table other_view_taxon as select * from taxon where taxon_name = 'amblyoponinaemystrium rogeri';
update other_view_taxon set taxon_name = 'amblyoponinaemystrium zzventral', species = 'zzventral', status = 'morphotaxon', antcat = 0,
    antcat_id = null, author_date = null, author_date_html = null, source = 'specimen', insert_method = 'specimen', specimen_count = 1, image_count = 1;
insert into taxon select * from other_view_taxon;
update other_view_taxon set taxon_name = 'amblyoponinaemystrium zzfield', species = 'zzfield';
insert into taxon select * from other_view_taxon;
drop temporary table other_view_taxon;
drop temporary table if exists other_view_fixture;
create temporary table other_view_fixture as select * from specimen where code = 'casent0172015';
update other_view_fixture set code = 'casent0900011', taxon_name = 'amblyoponinaemystrium zzventral', species = 'zzventral',
    original_taxon_name = 'amblyoponinaemystrium zzventral', type_status = null, collectioncode = 'BLF90011', image_count = 2;
insert into specimen select * from other_view_fixture;
update other_view_fixture set code = 'casent0900012', taxon_name = 'amblyoponinaemystrium zzfield', species = 'zzfield',
    original_taxon_name = 'amblyoponinaemystrium zzfield', collectioncode = 'BLF90012', image_count = 1;
insert into specimen select * from other_view_fixture;
drop temporary table other_view_fixture;
insert into image (id, shot_type, source_table, image_of_id, shot_number, artist, copyright, license, upload_date, has_tiff, image_upload_id)
select m.id + n.i, n.shot, 'specimen', n.code, 1, 1, 1, 1, '2026-11-20 09:00:00', 0, 1
  from (select max(id) id from image) m,
       (select 1 i, 'v' shot, 'casent0900011' code union all select 2, 'l', 'casent0900011' union all select 3, 'f', 'casent0900012') n;
