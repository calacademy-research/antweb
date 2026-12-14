-- Nightly image scores (Brian Fisher, 2026-12-14). tools/imagepick/image_score_nightly.py creates this table itself
-- on its first run; kept here as the record. Undo: drop table image_score;
create table if not exists image_score (
  image_id int not null primary key,
  image_of_id varchar(128) not null,
  shot_type varchar(8) not null,
  shot_number int not null,
  file_exists tinyint not null,
  bytes int null,
  width int null,
  height int null,
  lap_var double null,
  tenengrad double null,
  contrast double null,
  bg_frac double null,
  error varchar(200) null,
  scorer_version varchar(20) not null,
  scored_at datetime not null,
  key image_score_code (image_of_id)
) default charset = utf8mb4;
