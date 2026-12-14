-- Candidate specimens for the image auto-pick study (Brian Fisher, 2026-12-13). Read-only.
-- One row per imaged specimen of every valid species or subspecies that has a curator pick (taxon_prop
-- workerSpecimen, queenSpecimen, maleSpecimen) for the specimen's caste. The study learns from the picks.
-- Columns: code, taxon_name, caste, is_type, artist (photographer name of its head image, else its first image),
-- upload_date (first image), picked (1 = the curator's pick for that species and caste).
select s.code, s.taxon_name, s.caste,
       (s.type_status is not null and s.type_status <> '') as is_type,
       coalesce(a.name, '') as artist,
       min(i.upload_date) as upload_date,
       max(tp.value is not null) as picked
from specimen s
join image i on i.image_of_id = s.code
join taxon t on t.taxon_name = s.taxon_name and t.status = 'valid' and t.taxarank in ('species', 'subspecies')
join (select distinct taxon_name,
             case prop when 'workerSpecimen' then 'worker' when 'queenSpecimen' then 'queen' else 'male' end as caste
      from taxon_prop where prop in ('workerSpecimen', 'queenSpecimen', 'maleSpecimen')) pc
  on pc.taxon_name = s.taxon_name and pc.caste = s.caste
left join taxon_prop tp on tp.taxon_name = s.taxon_name and tp.value = s.code
     and tp.prop in ('workerSpecimen', 'queenSpecimen', 'maleSpecimen')
left join image ih on ih.image_of_id = s.code and ih.shot_type = 'h' and ih.shot_number = 1
left join artist a on a.id = coalesce(ih.artist, i.artist)
group by s.code, s.taxon_name, s.caste, is_type, artist;
