-- Red-flagged specimens for the local test site (tools/localsite of the local-site branch; its seed.py loads none).
-- Two specimens AntWeb red-flagged, as an upload writes them (specimen.flag = 'red', the reason in issue):
--   casent0900001  Mystrium rogeri, Diana, with a head, a profile and a dorsal image (a red-flagged specimen of an imaged species)
--   casent0900002  Mystrium mysticum, Sava, no image
-- Load after the seed (it can be loaded again):
--   tools/localsite/run.sh --name NAME mysql < tools/localsite/red-flag-fixture.sql
-- Used by tests/e2e/test_browser.py (the tests named test_red_flagged_...), which skip on a site without such specimens.
delete from image where image_of_id in ('casent0900001', 'casent0900002');
delete from specimen where code in ('casent0900001', 'casent0900002');
drop temporary table if exists red_flag_fixture;
create temporary table red_flag_fixture as select * from specimen where code = 'casent0172015';
update red_flag_fixture set code = 'casent0900001', flag = 'red', issue = 'Coordinates are outside the country', type_status = null,
    collectioncode = 'BLF90001', image_count = 3;
insert into specimen select * from red_flag_fixture;
update red_flag_fixture set code = 'casent0900002', taxon_name = 'amblyoponinaemystrium mysticum', species = 'mysticum',
    original_taxon_name = 'amblyoponinaemystrium mysticum', adm1 = 'Sava', collectioncode = 'BLF90002', image_count = 0;
insert into specimen select * from red_flag_fixture;
drop temporary table red_flag_fixture;
insert into image (id, shot_type, source_table, image_of_id, shot_number, artist, copyright, license, upload_date, has_tiff, image_upload_id)
select m.id + n.i, n.shot, 'specimen', 'casent0900001', 1, 1, 1, 1, '2026-11-20 09:00:00', 0, 1
  from (select max(id) id from image) m, (select 1 i, 'h' shot union all select 2, 'p' union all select 3, 'd') n;
