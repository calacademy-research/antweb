# Image auto-pick study

Brian Fisher, 2026-12-13: AntWeb should choose a good enough specimen image for a species and caste when no curator
has picked one (about 90% of cases good enough), and adjust as new images are uploaded. Curator picks always win;
a computed choice is shown as "suggested". This folder holds the read-only measurement that comes first: which
measures make the specimens Brian picked (1,340 picks, 1,055 with a choice) stand out from the alternatives.

Findings so far (production, 13 Dec): a full head, profile and dorsal set is in 99.3% of picks; a non-type is picked
over a type 73% of the time; the AntWeb imaging lab photographers are favoured over museum type photography; newer
images are not. The rule "full set, non-type, photographer pick rate, code" gives the curator's pick 40% of the time
and has it in its top 3 80% of the time. score_images.py adds image measures (sharpness, contrast, framing, size).

## Run (staging server, read-only)

1. Candidates, from staging's database (a copy of production):

       mkdir -p /root/imagepick && cd /root/imagepick
       F=/root/antweb-next/etc/db.properties
       docker exec -i -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -B -u "$(sed -n 's/^user=//p' "$F")" ant < candidates.sql > candidates.tsv

2. Measures, in a throwaway container that sees the image folder read-only:

       docker run --rm -v /mnt/antweb/images:/images:ro -v /root/imagepick:/work -w /work python:3.12-slim \
         sh -c 'pip install --quiet pillow numpy && python3 score_images.py --candidates candidates.tsv --images /images --out scores.tsv --workers 2'

3. Copy candidates.tsv and scores.tsv to the Mac and attach them in the AntWeb chat.

## Nightly scores (from 2026-12-14)

Brian Fisher, 2026-12-14: score every image, and improve the scoring little by little. `image_score_nightly.py` runs at
22:00 Pacific (`image-score.cron`, installed by hand in /etc/cron.d/antweb-image-score, staging first): up to 20,000
images a night not yet scored (head, profile, dorsal; the medium JPEG), into the table `image_score`, stopping at 00:45.
Log: `journalctl -t image-score`. `--check-sizes 1000` compares medium and high files on 1,000 head images.
Nothing on the site reads the scores yet; the suggestion changes only after the scores are compared with the curators'
picks and Brian has seen the numbers.
