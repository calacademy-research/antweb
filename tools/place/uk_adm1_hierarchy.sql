-- uk_adm1_hierarchy.sql: the United Kingdom's adm1s become its four nations, its counties and districts the adm2s.
--
-- Why: Brian Fisher, 2026-12-05: "adm0 adm1 adm2 are place heirchies: if UK = adm0 then I think Wales has to be adm1."
-- Until now the 214 counties and districts were the valid adm1 rows and England, Scotland, Wales and Northern Ireland
-- were rejected (Michele Esposito, 2026-12-05). The place table has no adm2 rank: a county stays an adm1-rank row that
-- is not valid, names its nation in valid_name and is marked source = 'adm2' (GeolocaleMgr.ADM2_SOURCE). The upload
-- then stores "Kent" in the Adm1 column as adm1 England, adm2 Kent (PR #428).
--
-- Run by hand, once, on staging and then on production, after PR #428 is deployed there (the daily place step skips
-- the United Kingdom from that PR on). Then reload the places: technical.do, "countries and adm1s (geolocales)".
-- tests/unit/test_uk_adm1_hierarchy_sql.py checks this file (the marker, the backups first, every name once).
--
-- 0. Before: no row may carry the marker yet. This must return no rows; if it returns any, stop.
select parent, count(*) n from geolocale where georank='adm1' and source='adm2' group by parent;

-- 1. Backups (the rollback at the end reads them).

create table place_uk_hier_bak_20261206 as select * from geolocale where georank='adm1' and parent='United Kingdom';
create table place_uk_hier_spec_20261206 as select code, adm1, adm2 from specimen where country='United Kingdom';

-- 2. The four nations are the valid adm1s. A valid row names no other row: valid_name is cleared (a nation that kept
--    one would not be listed on bioregionCountryList.do, nor its counties under it).
update geolocale set is_valid=1, valid_name=null where georank='adm1' and parent='United Kingdom' and name in (
    'England', 'Scotland', 'Wales', 'Northern Ireland'
);

-- 3. England's counties and districts (149), and five old rows: Durham (another name of Durham, County), Greater
--    London, and Bournemouth, Poole and Northamptonshire (units merged or split since; they named nothing).
update geolocale set is_valid=0, valid_name='England', source='adm2' where georank='adm1' and parent='United Kingdom' and is_valid=1 and name in (
    'Barking and Dagenham', 'Barnet', 'Barnsley', 'Bath and North East Somerset', 'Bedford', 'Bexley',
    'Birmingham', 'Blackburn with Darwen', 'Blackpool', 'Bolton', 'Bracknell Forest', 'Bradford', 'Brent',
    'Brighton and Hove', 'Bristol, City of', 'Bromley', 'Buckinghamshire', 'Bury', 'Calderdale',
    'Cambridgeshire', 'Camden', 'Central Bedfordshire', 'Cheshire East', 'Cheshire West and Chester',
    'Cornwall', 'Coventry', 'Croydon', 'Cumbria', 'Darlington', 'Derby', 'Derbyshire', 'Devon', 'Doncaster',
    'Dorset', 'Dudley', 'Durham, County', 'Ealing', 'East Riding of Yorkshire', 'East Sussex', 'Enfield',
    'Essex', 'Gateshead', 'Gloucestershire', 'Greenwich', 'Hackney', 'Halton', 'Hammersmith and Fulham',
    'Hampshire', 'Haringey', 'Harrow', 'Hartlepool', 'Havering', 'Herefordshire', 'Hertfordshire', 'Hillingdon',
    'Hounslow', 'Isle of Wight', 'Isles of Scilly', 'Islington', 'Kensington and Chelsea', 'Kent',
    'Kingston upon Hull, City of', 'Kingston upon Thames', 'Kirklees', 'Knowsley', 'Lambeth', 'Lancashire',
    'Leeds', 'Leicester', 'Leicestershire', 'Lewisham', 'Lincolnshire', 'Liverpool', 'London, City of', 'Luton',
    'Manchester', 'Medway', 'Merton', 'Middlesbrough', 'Milton Keynes', 'Newcastle upon Tyne', 'Newham',
    'Norfolk', 'North East Lincolnshire', 'North Lincolnshire', 'North Somerset', 'North Tyneside',
    'North Yorkshire', 'Northumberland', 'Nottingham', 'Nottinghamshire', 'Oldham', 'Oxfordshire',
    'Peterborough', 'Plymouth', 'Portsmouth', 'Reading', 'Redbridge', 'Redcar and Cleveland',
    'Richmond upon Thames', 'Rochdale', 'Rotherham', 'Rutland', 'Salford', 'Sandwell', 'Sefton', 'Sheffield',
    'Shropshire', 'Slough', 'Solihull', 'Somerset', 'South Gloucestershire', 'South Tyneside', 'Southampton',
    'Southend-on-Sea', 'Southwark', 'St. Helens', 'Staffordshire', 'Stockport', 'Stockton-on-Tees',
    'Stoke-on-Trent', 'Suffolk', 'Sunderland', 'Surrey', 'Sutton', 'Swindon', 'Tameside', 'Telford and Wrekin',
    'Thurrock', 'Torbay', 'Tower Hamlets', 'Trafford', 'Wakefield', 'Walsall', 'Waltham Forest', 'Wandsworth',
    'Warrington', 'Warwickshire', 'West Berkshire', 'West Sussex', 'Westminster', 'Wigan', 'Wiltshire',
    'Windsor and Maidenhead', 'Wirral', 'Wokingham', 'Wolverhampton', 'Worcestershire', 'York'
);
update geolocale set valid_name='England', source='adm2' where georank='adm1' and parent='United Kingdom' and is_valid=0 and name in (
    'Bournemouth', 'Durham', 'Greater London', 'Northamptonshire', 'Poole'
);

-- 4. Scotland's council areas (32).
update geolocale set is_valid=0, valid_name='Scotland', source='adm2' where georank='adm1' and parent='United Kingdom' and is_valid=1 and name in (
    'Aberdeen City', 'Aberdeenshire', 'Angus', 'Argyll and Bute', 'Clackmannanshire', 'Dumfries and Galloway',
    'Dundee City', 'East Ayrshire', 'East Dunbartonshire', 'East Lothian', 'East Renfrewshire',
    'Edinburgh, City of', 'Eilean Siar', 'Falkirk', 'Fife', 'Glasgow City', 'Highland', 'Inverclyde',
    'Midlothian', 'Moray', 'North Ayrshire', 'North Lanarkshire', 'Orkney Islands', 'Perth and Kinross',
    'Renfrewshire', 'Scottish Borders', 'Shetland Islands', 'South Ayrshire', 'South Lanarkshire', 'Stirling',
    'West Dunbartonshire', 'West Lothian'
);

-- 5. Wales's principal areas (22), and one old row.
update geolocale set is_valid=0, valid_name='Wales', source='adm2' where georank='adm1' and parent='United Kingdom' and is_valid=1 and name in (
    'Blaenau Gwent', 'Bridgend', 'Caerphilly', 'Cardiff', 'Carmarthenshire', 'Ceredigion', 'Conwy',
    'Denbighshire', 'Flintshire', 'Gwynedd', 'Isle of Anglesey', 'Merthyr Tydfil', 'Monmouthshire',
    'Neath Port Talbot', 'Newport', 'Pembrokeshire', 'Powys', 'Rhondda Cynon Taff', 'Swansea', 'Torfaen',
    'Vale of Glamorgan, The', 'Wrexham'
);
update geolocale set valid_name='Wales', source='adm2' where georank='adm1' and parent='United Kingdom' and is_valid=0 and name in (
    'Vale of Glamorgan'
);

-- 6. Northern Ireland's districts (11), and three old rows.
update geolocale set is_valid=0, valid_name='Northern Ireland', source='adm2' where georank='adm1' and parent='United Kingdom' and is_valid=1 and name in (
    'Antrim and Newtownabbey', 'Ards and North Down', 'Armagh City, Banbridge and Craigavon', 'Belfast City',
    'Causeway Coast and Glens', 'Derry and Strabane', 'Fermanagh and Omagh', 'Lisburn and Castlereagh',
    'Mid and East Antrim', 'Mid-Ulster', 'Newry, Mourne and Down'
);
update geolocale set valid_name='Northern Ireland', source='adm2' where georank='adm1' and parent='United Kingdom' and is_valid=0 and name in (
    'Armagh, Banbridge and Craigavon', 'Belfast', 'Mid Ulster'
);

-- 6b. Any other row that is another name of a unit converted above (valid_name = a county) follows it: it becomes an
--     adm2 of the same nation. Left alone it would name a row that is no longer valid and stop being read. Production
--     had none on 2026-12-05 (229 rows: 4 nations, 214 units, the 9 old rows named above, and Channel Islands and
--     Isle of Man, which are not part of the United Kingdom and are left as they are); this is for a row added since.
update geolocale o join geolocale c on c.georank='adm1' and c.parent='United Kingdom' and c.source='adm2' and c.name=o.valid_name
  set o.valid_name=c.valid_name, o.source='adm2'
  where o.georank='adm1' and o.parent='United Kingdom' and o.is_valid=0 and o.id<>c.id and (o.source is null or o.source<>'adm2');

-- 7. Specimens: the county in adm1 moves to adm2 and the nation becomes the adm1. An adm2 that is itself a county
--    stays (it is the finer one); any other adm2 (a vaguer text) is replaced by the county.
update specimen s join geolocale g on g.georank='adm1' and g.parent='United Kingdom' and g.source='adm2' and g.name=s.adm1 left join geolocale k on k.georank='adm1' and k.parent='United Kingdom' and k.source='adm2' and k.name=s.adm2 and k.name<>'Greater London' set s.adm2=if(k.id is null, g.name, s.adm2), s.adm1=g.valid_name where s.country='United Kingdom';

-- 8. Checks.
--    a. Expected on production: is_valid 1: 4 rows; is_valid 0 / source adm2: 223 rows; is_valid 0 / source Flickr: 2 rows
--       (Channel Islands, Isle of Man).
select is_valid, ifnull(source,'') source, count(*) n from geolocale where georank='adm1' and parent='United Kingdom' group by 1,2;
--    b. The adm2 rows of each nation. Expected: England 154, Scotland 32, Wales 23, Northern Ireland 14 (a smaller
--       number means a name in the lists above is written differently in the table).
select valid_name, count(*) n from geolocale where georank='adm1' and parent='United Kingdom' and source='adm2' group by valid_name;
--    c. Rows that are not valid and name no valid adm1 of the United Kingdom. Expected: Channel Islands and Isle of Man
--       (not part of the United Kingdom; retired rows), and no other.
select o.name, o.valid_name from geolocale o where o.georank='adm1' and o.parent='United Kingdom' and o.is_valid=0
  and not exists (select 1 from geolocale v where v.georank='adm1' and v.parent='United Kingdom' and v.is_valid=1 and v.name=o.valid_name);
--    d. The nations as they stand (is_live decides whether the country page lists them).
select name, is_valid, valid_name, is_live, ifnull(source,'') source from geolocale where georank='adm1' and parent='United Kingdom' and is_valid=1;
--    e. Specimens: only under the four nations, or with no adm1.
select adm1, count(*) specimens, sum(adm2 is not null and adm2<>'') with_adm2 from specimen where country='United Kingdom' group by 1 order by 2 desc;

-- Rollback (both statements, then reload the places):
--   update geolocale g join place_uk_hier_bak_20261206 b on b.id=g.id
--     set g.is_valid=b.is_valid, g.valid_name=b.valid_name, g.source=b.source;
--   update specimen s join place_uk_hier_spec_20261206 b on b.code=s.code set s.adm1=b.adm1, s.adm2=b.adm2;
-- The specimen rollback covers the specimens in the backup. A United Kingdom specimen uploaded after the change keeps
-- adm1 = its nation, which is not a valid adm1 after the rollback: list them with
--   select code, adm1, adm2 from specimen where country='United Kingdom' and code not in (select code from place_uk_hier_spec_20261206);
-- and upload them again, or set their adm1 by hand.
