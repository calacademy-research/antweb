-- six_adm1_gadm_level1.sql: Lithuania, Latvia, Malta, Kosovo, Azerbaijan and Slovenia take GADM level 1 as the adm1.
--
-- Why: Brian Fisher, 2026-12-05/06: adm0, adm1, adm2 are a place hierarchy; GADM level 1 (what GBIF shows) decides
-- which level is the adm1, ISO 3166-2 how names are written; where the two disagree on the level (Slovenia, Malta),
-- GADM. AntWeb had the municipalities and districts (GADM level 2) of these six countries as valid adm1s.
-- The adm1s now: Lithuania's 10 counties (ISO names), Latvia's 5 regions, Malta's 5 regions, Kosovo's 7 districts,
-- Azerbaijan's 10 economic regions, Slovenia's 12 statistical regions (GADM names: ISO has no such level for them).
-- GBIF's GADM level 2 (read 2026-12-06) gives the adm1 of each unit; a unit GADM does not have yet (a newer
-- municipality) follows the unit it was split from.
-- A unit stays an adm1-rank row that is not valid, valid_name = its adm1, source = 'adm2' (GeolocaleMgr.ADM2_SOURCE).
-- Two adm1s have the name of a unit inside them and keep that one row as the valid adm1: Prizren (Kosovo) and
-- Riga (Latvia; the row is spelled with its macron, and Riga without it stays another name of it).
-- Three rows that were other names become the adm1 of that name: Absheron, Lankaran, Nakhchivan (Azerbaijan).
-- Production's rows were read on 2026-12-06 (84 specimens in all). PR #432 must be live.
-- The file holds names with letters outside ASCII: run it with a client that reads UTF-8
-- (mysql --default-character-set=utf8mb4), once, on staging and then on production; then reload the places.
-- tests/unit/test_six_gadm_level1_sql.py reads this file.
set names utf8mb4;

-- 0. Before: no row of the six countries may carry the marker yet. This must return no rows; if it returns any, stop.
select parent, name, valid_name from geolocale where georank='adm1' and parent in ('Azerbaijan', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia') and source='adm2';

-- 1. Backups (the rollback at the end reads them).
create table place_six_gadm1_bak_20261206 as select * from geolocale where georank='adm1' and parent in ('Azerbaijan', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia');
create table place_six_gadm1_spec_20261206 as select code, country, adm1, adm2 from specimen where country in ('Azerbaijan', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia');

-- 2. Each unit and its adm1 (the columns take the place table's own character set and collation).
create temporary table gadm1_map as select parent as country, name as unit, name as adm1 from geolocale where 1=0;
create temporary table gadm1_adm1 as select parent as country, name as adm1 from geolocale where 1=0;
insert into gadm1_map (country, unit, adm1) values
  ('Azerbaijan', 'Abşeron', 'Absheron'),
  ('Azerbaijan', 'Bakı', 'Absheron'),
  ('Azerbaijan', 'Sumqayıt', 'Absheron'),
  ('Azerbaijan', 'Xızı', 'Absheron');
insert into gadm1_map (country, unit, adm1) values
  ('Azerbaijan', 'Ağcabədi', 'Aran'),
  ('Azerbaijan', 'Ağdaş', 'Aran'),
  ('Azerbaijan', 'Beyləqan', 'Aran'),
  ('Azerbaijan', 'Biləsuvar', 'Aran'),
  ('Azerbaijan', 'Bərdə', 'Aran'),
  ('Azerbaijan', 'Göyçay', 'Aran'),
  ('Azerbaijan', 'Hacıqabul', 'Aran'),
  ('Azerbaijan', 'Kürdəmir', 'Aran'),
  ('Azerbaijan', 'Mingacevir City', 'Aran'),
  ('Azerbaijan', 'Neftçala', 'Aran'),
  ('Azerbaijan', 'Saatlı', 'Aran'),
  ('Azerbaijan', 'Sabirabad', 'Aran'),
  ('Azerbaijan', 'Salyan', 'Aran'),
  ('Azerbaijan', 'Ucar', 'Aran'),
  ('Azerbaijan', 'Yevlax', 'Aran'),
  ('Azerbaijan', 'Zərdab', 'Aran'),
  ('Azerbaijan', 'İmişli', 'Aran'),
  ('Azerbaijan', 'Şirvan', 'Aran');
insert into gadm1_map (country, unit, adm1) values
  ('Azerbaijan', 'Ağsu', 'Daglig-Shirvan'),
  ('Azerbaijan', 'Qobustan', 'Daglig-Shirvan'),
  ('Azerbaijan', 'İsmayıllı', 'Daglig-Shirvan'),
  ('Azerbaijan', 'Şamaxı', 'Daglig-Shirvan');
insert into gadm1_map (country, unit, adm1) values
  ('Azerbaijan', 'Ağstafa', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Daşkəsən', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Ganja City', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Goranboy', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Göygöl', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Gədəbəy', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Naftalan', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Qazax', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Samux', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Tovuz', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Şəmkir', 'Ganja-Qazakh');
insert into gadm1_map (country, unit, adm1) values
  ('Azerbaijan', 'Kəlbəcər', 'Kalbajar-Lachin'),
  ('Azerbaijan', 'Laçın', 'Kalbajar-Lachin'),
  ('Azerbaijan', 'Qubadlı', 'Kalbajar-Lachin'),
  ('Azerbaijan', 'Zəngilan', 'Kalbajar-Lachin');
insert into gadm1_map (country, unit, adm1) values
  ('Azerbaijan', 'Astara', 'Lankaran'),
  ('Azerbaijan', 'Cəlilabad', 'Lankaran'),
  ('Azerbaijan', 'Lerik', 'Lankaran'),
  ('Azerbaijan', 'Lənkəran', 'Lankaran'),
  ('Azerbaijan', 'Masallı', 'Lankaran'),
  ('Azerbaijan', 'Yardımlı', 'Lankaran');
insert into gadm1_map (country, unit, adm1) values
  ('Azerbaijan', 'Babək', 'Nakhchivan'),
  ('Azerbaijan', 'Culfa', 'Nakhchivan'),
  ('Azerbaijan', 'Naxçıvan', 'Nakhchivan'),
  ('Azerbaijan', 'Ordubad', 'Nakhchivan'),
  ('Azerbaijan', 'Sədərək', 'Nakhchivan'),
  ('Azerbaijan', 'Şahbuz', 'Nakhchivan'),
  ('Azerbaijan', 'Şərur', 'Nakhchivan');
insert into gadm1_map (country, unit, adm1) values
  ('Azerbaijan', 'Quba', 'Quba-Khachmaz'),
  ('Azerbaijan', 'Qusar', 'Quba-Khachmaz'),
  ('Azerbaijan', 'Siyəzən', 'Quba-Khachmaz'),
  ('Azerbaijan', 'Xaçmaz', 'Quba-Khachmaz'),
  ('Azerbaijan', 'Şabran', 'Quba-Khachmaz');
insert into gadm1_map (country, unit, adm1) values
  ('Azerbaijan', 'Balakən', 'Shaki-Zaqatala'),
  ('Azerbaijan', 'Oğuz', 'Shaki-Zaqatala'),
  ('Azerbaijan', 'Qax', 'Shaki-Zaqatala'),
  ('Azerbaijan', 'Qəbələ', 'Shaki-Zaqatala'),
  ('Azerbaijan', 'Shaki', 'Shaki-Zaqatala'),
  ('Azerbaijan', 'Shaki City', 'Shaki-Zaqatala'),
  ('Azerbaijan', 'Zaqatala', 'Shaki-Zaqatala');
insert into gadm1_map (country, unit, adm1) values
  ('Azerbaijan', 'Ağdam', 'Yukhari-Karabakh'),
  ('Azerbaijan', 'Cəbrayıl', 'Yukhari-Karabakh'),
  ('Azerbaijan', 'Füzuli', 'Yukhari-Karabakh'),
  ('Azerbaijan', 'Tərtər', 'Yukhari-Karabakh'),
  ('Azerbaijan', 'Xocalı', 'Yukhari-Karabakh'),
  ('Azerbaijan', 'Xocavənd', 'Yukhari-Karabakh'),
  ('Azerbaijan', 'Şuşa', 'Yukhari-Karabakh');
insert into gadm1_map (country, unit, adm1) values
  ('Kosovo', 'Gjilan', 'Gnjilane'),
  ('Kosovo', 'Kamenicë', 'Gnjilane'),
  ('Kosovo', 'Kllokot', 'Gnjilane'),
  ('Kosovo', 'Partesh', 'Gnjilane'),
  ('Kosovo', 'Ranillug', 'Gnjilane'),
  ('Kosovo', 'Viti', 'Gnjilane');
insert into gadm1_map (country, unit, adm1) values
  ('Kosovo', 'Leposaviq', 'Kosovska Mitrovica'),
  ('Kosovo', 'Mitrovicë e Jug', 'Kosovska Mitrovica'),
  ('Kosovo', 'Mitrovicë e Veriut', 'Kosovska Mitrovica'),
  ('Kosovo', 'Skenderaj', 'Kosovska Mitrovica'),
  ('Kosovo', 'Vushtrri', 'Kosovska Mitrovica'),
  ('Kosovo', 'Zubin Potok', 'Kosovska Mitrovica'),
  ('Kosovo', 'Zveçan', 'Kosovska Mitrovica');
insert into gadm1_map (country, unit, adm1) values
  ('Kosovo', 'Istog', 'Pećki'),
  ('Kosovo', 'Klinë', 'Pećki'),
  ('Kosovo', 'Pejë', 'Pećki');
insert into gadm1_map (country, unit, adm1) values
  ('Kosovo', 'Fushë Kosovë', 'Pristina'),
  ('Kosovo', 'Gllogovc', 'Pristina'),
  ('Kosovo', 'Graçanicë', 'Pristina'),
  ('Kosovo', 'Lipjan', 'Pristina'),
  ('Kosovo', 'Novobërdë', 'Pristina'),
  ('Kosovo', 'Obiliq', 'Pristina'),
  ('Kosovo', 'Podujevë', 'Pristina'),
  ('Kosovo', 'Prishtinë', 'Pristina');
insert into gadm1_map (country, unit, adm1) values
  ('Kosovo', 'Dragash', 'Prizren'),
  ('Kosovo', 'Malishevë', 'Prizren'),
  ('Kosovo', 'Mamushë', 'Prizren'),
  ('Kosovo', 'Suharekë', 'Prizren');
insert into gadm1_map (country, unit, adm1) values
  ('Kosovo', 'Ferizaj', 'Uroševac'),
  ('Kosovo', 'Hani i Elezit', 'Uroševac'),
  ('Kosovo', 'Kaçanik', 'Uroševac'),
  ('Kosovo', 'Shtime', 'Uroševac'),
  ('Kosovo', 'Shtërpcë', 'Uroševac');
insert into gadm1_map (country, unit, adm1) values
  ('Kosovo', 'Deçan', 'Đakovica'),
  ('Kosovo', 'Gjakovë', 'Đakovica'),
  ('Kosovo', 'Junik', 'Đakovica'),
  ('Kosovo', 'Rahovec', 'Đakovica');
insert into gadm1_map (country, unit, adm1) values
  ('Latvia', 'Kuldīgas', 'Kurzeme'),
  ('Latvia', 'Kuldīgas Rajons', 'Kurzeme'),
  ('Latvia', 'Liepāja', 'Kurzeme'),
  ('Latvia', 'Saldus novads', 'Kurzeme'),
  ('Latvia', 'Talsu novads', 'Kurzeme'),
  ('Latvia', 'Vaiņodes', 'Kurzeme'),
  ('Latvia', 'Ventspils novads', 'Kurzeme');
insert into gadm1_map (country, unit, adm1) values
  ('Latvia', 'Balvu novads', 'Latgale'),
  ('Latvia', 'Daugavpils', 'Latgale'),
  ('Latvia', 'Daugavpils municipality', 'Latgale'),
  ('Latvia', 'Krāslavas', 'Latgale'),
  ('Latvia', 'Krāslavas Rajons', 'Latgale'),
  ('Latvia', 'Ludzas', 'Latgale'),
  ('Latvia', 'Ludzas Rajons', 'Latgale'),
  ('Latvia', 'Līvānu novads', 'Latgale'),
  ('Latvia', 'Preiļu novads', 'Latgale'),
  ('Latvia', 'Riebiņu', 'Latgale'),
  ('Latvia', 'Rugāju', 'Latgale'),
  ('Latvia', 'Rēzekne', 'Latgale'),
  ('Latvia', 'Rēzeknes novads', 'Latgale'),
  ('Latvia', 'Viļakas', 'Latgale'),
  ('Latvia', 'Vārkavas', 'Latgale');
insert into gadm1_map (country, unit, adm1) values
  ('Latvia', 'Jūrmala', 'Rīga'),
  ('Latvia', 'Limbažu', 'Rīga'),
  ('Latvia', 'Limbažu Rajons', 'Rīga'),
  ('Latvia', 'Mālpils', 'Rīga'),
  ('Latvia', 'Mārupes novads', 'Rīga'),
  ('Latvia', 'Ogres novads', 'Rīga'),
  ('Latvia', 'Olaines novads', 'Rīga'),
  ('Latvia', 'Ropažu novads', 'Rīga'),
  ('Latvia', 'Salacgrīvas', 'Rīga'),
  ('Latvia', 'Salaspils novads', 'Rīga'),
  ('Latvia', 'Saulkrastu novads', 'Rīga'),
  ('Latvia', 'Siguldas novads', 'Rīga'),
  ('Latvia', 'Stopiņu', 'Rīga'),
  ('Latvia', 'Tukuma', 'Rīga'),
  ('Latvia', 'Tukuma Rajons', 'Rīga'),
  ('Latvia', 'Ādažu novads', 'Rīga'),
  ('Latvia', 'Ķekavas novads', 'Rīga');
insert into gadm1_map (country, unit, adm1) values
  ('Latvia', 'Alūksnes novads', 'Vidzeme'),
  ('Latvia', 'Cēsu novads', 'Vidzeme'),
  ('Latvia', 'Gulbenes', 'Vidzeme'),
  ('Latvia', 'Gulbenes Rajons', 'Vidzeme'),
  ('Latvia', 'Kocēni', 'Vidzeme'),
  ('Latvia', 'Madonas novads', 'Vidzeme'),
  ('Latvia', 'Rūjienas', 'Vidzeme'),
  ('Latvia', 'Smiltenes novads', 'Vidzeme'),
  ('Latvia', 'Strenču', 'Vidzeme'),
  ('Latvia', 'Valkas novads', 'Vidzeme'),
  ('Latvia', 'Valmieras Novads', 'Vidzeme'),
  ('Latvia', 'Varakļānu novads', 'Vidzeme');
insert into gadm1_map (country, unit, adm1) values
  ('Latvia', 'Aizkraukles', 'Zemgale'),
  ('Latvia', 'Aizkraukles Rajons', 'Zemgale'),
  ('Latvia', 'Bauskas novads', 'Zemgale'),
  ('Latvia', 'Dobeles', 'Zemgale'),
  ('Latvia', 'Dobeles Rajons', 'Zemgale'),
  ('Latvia', 'Jelgava', 'Zemgale'),
  ('Latvia', 'Jelgavas', 'Zemgale'),
  ('Latvia', 'Jelgavas Rajons', 'Zemgale'),
  ('Latvia', 'Jēkabpils novads', 'Zemgale'),
  ('Latvia', 'Pļaviņu', 'Zemgale'),
  ('Latvia', 'Rundāles', 'Zemgale'),
  ('Latvia', 'Skrīveru', 'Zemgale'),
  ('Latvia', 'Tērvetes', 'Zemgale'),
  ('Latvia', 'Viesītes', 'Zemgale');
insert into gadm1_map (country, unit, adm1) values
  ('Lithuania', 'Alytaus miestas', 'Alytaus apskritis'),
  ('Lithuania', 'Alytus', 'Alytaus apskritis'),
  ('Lithuania', 'Druskininkai', 'Alytaus apskritis'),
  ('Lithuania', 'Lazdijai', 'Alytaus apskritis'),
  ('Lithuania', 'Varėna', 'Alytaus apskritis');
insert into gadm1_map (country, unit, adm1) values
  ('Lithuania', 'Birštono', 'Kauno apskritis'),
  ('Lithuania', 'Jonava', 'Kauno apskritis'),
  ('Lithuania', 'Kaišiadorys', 'Kauno apskritis'),
  ('Lithuania', 'Kaunas', 'Kauno apskritis'),
  ('Lithuania', 'Kauno miestas', 'Kauno apskritis'),
  ('Lithuania', 'Kėdainiai', 'Kauno apskritis'),
  ('Lithuania', 'Prienai', 'Kauno apskritis'),
  ('Lithuania', 'Raseiniai', 'Kauno apskritis');
insert into gadm1_map (country, unit, adm1) values
  ('Lithuania', 'Klaipėda', 'Klaipėdos apskritis'),
  ('Lithuania', 'Klaipėdos miestas', 'Klaipėdos apskritis'),
  ('Lithuania', 'Kretinga', 'Klaipėdos apskritis'),
  ('Lithuania', 'Neringa', 'Klaipėdos apskritis'),
  ('Lithuania', 'Palangos miestas', 'Klaipėdos apskritis'),
  ('Lithuania', 'Skuodas', 'Klaipėdos apskritis'),
  ('Lithuania', 'Šilutė', 'Klaipėdos apskritis');
insert into gadm1_map (country, unit, adm1) values
  ('Lithuania', 'Kalvarijos', 'Marijampolės apskritis'),
  ('Lithuania', 'Kazlų Rūdos', 'Marijampolės apskritis'),
  ('Lithuania', 'Marijampolė', 'Marijampolės apskritis'),
  ('Lithuania', 'Vilkaviškis', 'Marijampolės apskritis'),
  ('Lithuania', 'Šakiai', 'Marijampolės apskritis');
insert into gadm1_map (country, unit, adm1) values
  ('Lithuania', 'Biržai', 'Panevėžio apskritis'),
  ('Lithuania', 'Kupiškis', 'Panevėžio apskritis'),
  ('Lithuania', 'Panevėžio miestas', 'Panevėžio apskritis'),
  ('Lithuania', 'Panevėžys', 'Panevėžio apskritis'),
  ('Lithuania', 'Pasvalys', 'Panevėžio apskritis'),
  ('Lithuania', 'Rokiškis', 'Panevėžio apskritis');
insert into gadm1_map (country, unit, adm1) values
  ('Lithuania', 'Akmenė', 'Šiaulių apskritis'),
  ('Lithuania', 'Joniškis', 'Šiaulių apskritis'),
  ('Lithuania', 'Kelmė', 'Šiaulių apskritis'),
  ('Lithuania', 'Pakruojis', 'Šiaulių apskritis'),
  ('Lithuania', 'Radviliškis', 'Šiaulių apskritis'),
  ('Lithuania', 'Šiauliai', 'Šiaulių apskritis'),
  ('Lithuania', 'Šiaulių miestas', 'Šiaulių apskritis');
insert into gadm1_map (country, unit, adm1) values
  ('Lithuania', 'Jurbarkas', 'Tauragės apskritis'),
  ('Lithuania', 'Pagėgiai', 'Tauragės apskritis'),
  ('Lithuania', 'Tauragė', 'Tauragės apskritis'),
  ('Lithuania', 'Šilalė', 'Tauragės apskritis');
insert into gadm1_map (country, unit, adm1) values
  ('Lithuania', 'Mažeikiai', 'Telšių apskritis'),
  ('Lithuania', 'Plungė', 'Telšių apskritis'),
  ('Lithuania', 'Rietavo', 'Telšių apskritis'),
  ('Lithuania', 'Telšiai', 'Telšių apskritis');
insert into gadm1_map (country, unit, adm1) values
  ('Lithuania', 'Anykščiai', 'Utenos apskritis'),
  ('Lithuania', 'Ignalina', 'Utenos apskritis'),
  ('Lithuania', 'Molėtai', 'Utenos apskritis'),
  ('Lithuania', 'Utena', 'Utenos apskritis'),
  ('Lithuania', 'Visaginas', 'Utenos apskritis'),
  ('Lithuania', 'Zarasai', 'Utenos apskritis');
insert into gadm1_map (country, unit, adm1) values
  ('Lithuania', 'Elektrėnai', 'Vilniaus apskritis'),
  ('Lithuania', 'Trakai', 'Vilniaus apskritis'),
  ('Lithuania', 'Ukmergė', 'Vilniaus apskritis'),
  ('Lithuania', 'Vilniaus miestas', 'Vilniaus apskritis'),
  ('Lithuania', 'Vilnius', 'Vilniaus apskritis'),
  ('Lithuania', 'Šalčininkai', 'Vilniaus apskritis'),
  ('Lithuania', 'Širvintos', 'Vilniaus apskritis'),
  ('Lithuania', 'Švenčionys', 'Vilniaus apskritis');
insert into gadm1_map (country, unit, adm1) values
  ('Malta', 'Fontana', 'Għawdex'),
  ('Malta', 'Għajnsielem', 'Għawdex'),
  ('Malta', 'Għarb', 'Għawdex'),
  ('Malta', 'Għasri', 'Għawdex'),
  ('Malta', 'Kerċem', 'Għawdex'),
  ('Malta', 'Munxar', 'Għawdex'),
  ('Malta', 'Nadur', 'Għawdex'),
  ('Malta', 'Qala', 'Għawdex'),
  ('Malta', 'Rabat Gozo', 'Għawdex'),
  ('Malta', 'Saint Lawrence', 'Għawdex'),
  ('Malta', 'Sannat', 'Għawdex'),
  ('Malta', 'Xagħra', 'Għawdex'),
  ('Malta', 'Xewkija', 'Għawdex');
insert into gadm1_map (country, unit, adm1) values
  ('Malta', 'Birżebbuġa', 'Nofsinhar'),
  ('Malta', 'Gudja', 'Nofsinhar'),
  ('Malta', 'Għaxaq', 'Nofsinhar'),
  ('Malta', 'Kirkop', 'Nofsinhar'),
  ('Malta', 'Luqa', 'Nofsinhar'),
  ('Malta', 'Qormi', 'Nofsinhar'),
  ('Malta', 'Qrendi', 'Nofsinhar'),
  ('Malta', 'Safi', 'Nofsinhar'),
  ('Malta', 'Saint Lucia''s', 'Nofsinhar'),
  ('Malta', 'Siġġiewi', 'Nofsinhar'),
  ('Malta', 'Ħamrun', 'Nofsinhar'),
  ('Malta', 'Żebbuġ', 'Nofsinhar'),
  ('Malta', 'Żurrieq', 'Nofsinhar');
insert into gadm1_map (country, unit, adm1) values
  ('Malta', 'Dingli', 'Tramuntana'),
  ('Malta', 'Għargħur', 'Tramuntana'),
  ('Malta', 'Mellieħa', 'Tramuntana'),
  ('Malta', 'Mosta', 'Tramuntana'),
  ('Malta', 'Mġarr', 'Tramuntana'),
  ('Malta', 'Naxxar', 'Tramuntana'),
  ('Malta', 'Pembroke', 'Tramuntana'),
  ('Malta', 'Rabat Malta', 'Tramuntana'),
  ('Malta', 'Saint Paul''s Bay', 'Tramuntana'),
  ('Malta', 'Swieqi', 'Tramuntana');
insert into gadm1_map (country, unit, adm1) values
  ('Malta', 'Birgu', 'Xlokk'),
  ('Malta', 'Bormla', 'Xlokk'),
  ('Malta', 'Fgura', 'Xlokk'),
  ('Malta', 'Floriana', 'Xlokk'),
  ('Malta', 'Isla', 'Xlokk'),
  ('Malta', 'Kalkara', 'Xlokk'),
  ('Malta', 'Marsa', 'Xlokk'),
  ('Malta', 'Marsaskala', 'Xlokk'),
  ('Malta', 'Marsaxlokk', 'Xlokk'),
  ('Malta', 'Paola', 'Xlokk'),
  ('Malta', 'Tarxien', 'Xlokk'),
  ('Malta', 'Valletta', 'Xlokk'),
  ('Malta', 'Xgħajra', 'Xlokk'),
  ('Malta', 'Żabbar', 'Xlokk'),
  ('Malta', 'Żejtun', 'Xlokk');
insert into gadm1_map (country, unit, adm1) values
  ('Malta', 'Attard', 'Ċentrali'),
  ('Malta', 'Balzan', 'Ċentrali'),
  ('Malta', 'Birkirkara', 'Ċentrali'),
  ('Malta', 'Gżira', 'Ċentrali'),
  ('Malta', 'Iklin', 'Ċentrali'),
  ('Malta', 'Lija', 'Ċentrali'),
  ('Malta', 'Pietà', 'Ċentrali'),
  ('Malta', 'Saint John', 'Ċentrali'),
  ('Malta', 'Sliema', 'Ċentrali'),
  ('Malta', 'Ta'' Xbiex', 'Ċentrali');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Bled', 'Gorenjska'),
  ('Slovenia', 'Bohinj', 'Gorenjska'),
  ('Slovenia', 'Cerklje na Gorenjskem', 'Gorenjska'),
  ('Slovenia', 'Gorenja Vas-Poljane', 'Gorenjska'),
  ('Slovenia', 'Gorje', 'Gorenjska'),
  ('Slovenia', 'Jesenice', 'Gorenjska'),
  ('Slovenia', 'Jezersko', 'Gorenjska'),
  ('Slovenia', 'Kranj', 'Gorenjska'),
  ('Slovenia', 'Kranjska Gora', 'Gorenjska'),
  ('Slovenia', 'Naklo', 'Gorenjska'),
  ('Slovenia', 'Preddvor', 'Gorenjska'),
  ('Slovenia', 'Radovljica', 'Gorenjska'),
  ('Slovenia', 'Tržič', 'Gorenjska'),
  ('Slovenia', 'Šenčur', 'Gorenjska'),
  ('Slovenia', 'Škofja Loka', 'Gorenjska'),
  ('Slovenia', 'Železniki', 'Gorenjska'),
  ('Slovenia', 'Žiri', 'Gorenjska'),
  ('Slovenia', 'Žirovnica', 'Gorenjska');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Ajdovščina', 'Goriška'),
  ('Slovenia', 'Bovec', 'Goriška'),
  ('Slovenia', 'Brda', 'Goriška'),
  ('Slovenia', 'Cerkno', 'Goriška'),
  ('Slovenia', 'Idrija', 'Goriška'),
  ('Slovenia', 'Kobarid', 'Goriška'),
  ('Slovenia', 'Miren-Kostanjevica', 'Goriška'),
  ('Slovenia', 'Nova Gorica', 'Goriška'),
  ('Slovenia', 'Renče-Vogrsko', 'Goriška'),
  ('Slovenia', 'Tolmin', 'Goriška'),
  ('Slovenia', 'Vipava', 'Goriška'),
  ('Slovenia', 'Šempeter-Vrtojba', 'Goriška');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Črnomelj', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Dolenjske Toplice', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Kočevje', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Kostel', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Loški Potok', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Metlika', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Mirna', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Mirna Peč', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Mokronog-Trebelno', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Novo Mesto', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Osilnica', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Ribnica', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Semič', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Sodražica', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Straža', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Trebnje', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Šentjernej', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Šentrupert', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Škocjan', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Šmarješke Toplice', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Žužemberk', 'Jugovzhodna Slovenija');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Dravograd', 'Koroška'),
  ('Slovenia', 'Mežica', 'Koroška'),
  ('Slovenia', 'Mislinja', 'Koroška'),
  ('Slovenia', 'Muta', 'Koroška'),
  ('Slovenia', 'Podvelka', 'Koroška'),
  ('Slovenia', 'Prevalje', 'Koroška'),
  ('Slovenia', 'Radlje ob Dravi', 'Koroška'),
  ('Slovenia', 'Ravne na Koroškem', 'Koroška'),
  ('Slovenia', 'Ribnica na Pohorju', 'Koroška'),
  ('Slovenia', 'Slovenj Gradec', 'Koroška'),
  ('Slovenia', 'Vuzenica', 'Koroška'),
  ('Slovenia', 'Črna na Koroškem', 'Koroška');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Bloke', 'Notranjsko-kraška'),
  ('Slovenia', 'Cerknica', 'Notranjsko-kraška'),
  ('Slovenia', 'Ilirska Bistrica', 'Notranjsko-kraška'),
  ('Slovenia', 'Loška Dolina', 'Notranjsko-kraška'),
  ('Slovenia', 'Pivka', 'Notranjsko-kraška'),
  ('Slovenia', 'Postojna', 'Notranjsko-kraška');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Ankaran', 'Obalno-kraška'),
  ('Slovenia', 'Divača', 'Obalno-kraška'),
  ('Slovenia', 'Hrpelje-Kozina', 'Obalno-kraška'),
  ('Slovenia', 'Izola', 'Obalno-kraška'),
  ('Slovenia', 'Komen', 'Obalno-kraška'),
  ('Slovenia', 'Koper', 'Obalno-kraška'),
  ('Slovenia', 'Piran', 'Obalno-kraška'),
  ('Slovenia', 'Sežana', 'Obalno-kraška');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Borovnica', 'Osrednjeslovenska'),
  ('Slovenia', 'Brezovica', 'Osrednjeslovenska'),
  ('Slovenia', 'Dobrepolje', 'Osrednjeslovenska'),
  ('Slovenia', 'Dobrova-Polhov Gradec', 'Osrednjeslovenska'),
  ('Slovenia', 'Dol pri Ljubljani', 'Osrednjeslovenska'),
  ('Slovenia', 'Domžale', 'Osrednjeslovenska'),
  ('Slovenia', 'Grosuplje', 'Osrednjeslovenska'),
  ('Slovenia', 'Horjul', 'Osrednjeslovenska'),
  ('Slovenia', 'Ig', 'Osrednjeslovenska'),
  ('Slovenia', 'Ivančna Gorica', 'Osrednjeslovenska'),
  ('Slovenia', 'Kamnik', 'Osrednjeslovenska'),
  ('Slovenia', 'Komenda', 'Osrednjeslovenska'),
  ('Slovenia', 'Litija', 'Osrednjeslovenska'),
  ('Slovenia', 'Ljubljana', 'Osrednjeslovenska'),
  ('Slovenia', 'Log-Dragomer', 'Osrednjeslovenska'),
  ('Slovenia', 'Logatec', 'Osrednjeslovenska'),
  ('Slovenia', 'Lukovica', 'Osrednjeslovenska'),
  ('Slovenia', 'Medvode', 'Osrednjeslovenska'),
  ('Slovenia', 'Mengeš', 'Osrednjeslovenska'),
  ('Slovenia', 'Moravče', 'Osrednjeslovenska'),
  ('Slovenia', 'Trzin', 'Osrednjeslovenska'),
  ('Slovenia', 'Velike Lašče', 'Osrednjeslovenska'),
  ('Slovenia', 'Vodice', 'Osrednjeslovenska'),
  ('Slovenia', 'Vrhnika', 'Osrednjeslovenska'),
  ('Slovenia', 'Škofljica', 'Osrednjeslovenska'),
  ('Slovenia', 'Šmartno pri Litiji', 'Osrednjeslovenska');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Benedikt', 'Podravska'),
  ('Slovenia', 'Cerkvenjak', 'Podravska'),
  ('Slovenia', 'Cirkulane', 'Podravska'),
  ('Slovenia', 'Destrnik', 'Podravska'),
  ('Slovenia', 'Dornava', 'Podravska'),
  ('Slovenia', 'Duplek', 'Podravska'),
  ('Slovenia', 'Gorišnica', 'Podravska'),
  ('Slovenia', 'Hajdina', 'Podravska'),
  ('Slovenia', 'Hoče-Slivnica', 'Podravska'),
  ('Slovenia', 'Juršinci', 'Podravska'),
  ('Slovenia', 'Kidričevo', 'Podravska'),
  ('Slovenia', 'Kungota', 'Podravska'),
  ('Slovenia', 'Lenart', 'Podravska'),
  ('Slovenia', 'Lovrenc na Pohorju', 'Podravska'),
  ('Slovenia', 'Majšperk', 'Podravska'),
  ('Slovenia', 'Makole', 'Podravska'),
  ('Slovenia', 'Maribor', 'Podravska'),
  ('Slovenia', 'Markovci', 'Podravska'),
  ('Slovenia', 'Miklavž na Dravskem Polju', 'Podravska'),
  ('Slovenia', 'Oplotnica', 'Podravska'),
  ('Slovenia', 'Ormož', 'Podravska'),
  ('Slovenia', 'Pesnica', 'Podravska'),
  ('Slovenia', 'Podlehnik', 'Podravska'),
  ('Slovenia', 'Poljčane', 'Podravska'),
  ('Slovenia', 'Ptuj', 'Podravska'),
  ('Slovenia', 'Rače-Fram', 'Podravska'),
  ('Slovenia', 'Ruše', 'Podravska'),
  ('Slovenia', 'Selnica ob Dravi', 'Podravska'),
  ('Slovenia', 'Slovenska Bistrica', 'Podravska'),
  ('Slovenia', 'Središče ob Dravi', 'Podravska'),
  ('Slovenia', 'Starše', 'Podravska'),
  ('Slovenia', 'Sveta Ana', 'Podravska'),
  ('Slovenia', 'Sveta Trojica v Slovenskih Goricah', 'Podravska'),
  ('Slovenia', 'Sveti Andraž v Slovenskih Goricah', 'Podravska'),
  ('Slovenia', 'Sveti Jurij v Slovenskih Goricah', 'Podravska'),
  ('Slovenia', 'Sveti Tomaž', 'Podravska'),
  ('Slovenia', 'Trnovska vas', 'Podravska'),
  ('Slovenia', 'Videm', 'Podravska'),
  ('Slovenia', 'Zavrč', 'Podravska'),
  ('Slovenia', 'Šentilj', 'Podravska'),
  ('Slovenia', 'Žetale', 'Podravska');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Apače', 'Pomurska'),
  ('Slovenia', 'Beltinci', 'Pomurska'),
  ('Slovenia', 'Cankova', 'Pomurska'),
  ('Slovenia', 'Dobrovnik', 'Pomurska'),
  ('Slovenia', 'Gornja Radgona', 'Pomurska'),
  ('Slovenia', 'Gornji Petrovci', 'Pomurska'),
  ('Slovenia', 'Grad', 'Pomurska'),
  ('Slovenia', 'Hodoš', 'Pomurska'),
  ('Slovenia', 'Kobilje', 'Pomurska'),
  ('Slovenia', 'Križevci', 'Pomurska'),
  ('Slovenia', 'Kuzma', 'Pomurska'),
  ('Slovenia', 'Lendava', 'Pomurska'),
  ('Slovenia', 'Ljutomer', 'Pomurska'),
  ('Slovenia', 'Moravske Toplice', 'Pomurska'),
  ('Slovenia', 'Murska Sobota', 'Pomurska'),
  ('Slovenia', 'Odranci', 'Pomurska'),
  ('Slovenia', 'Puconci', 'Pomurska'),
  ('Slovenia', 'Radenci', 'Pomurska'),
  ('Slovenia', 'Razkrižje', 'Pomurska'),
  ('Slovenia', 'Rogašovci', 'Pomurska'),
  ('Slovenia', 'Sveti Jurij ob Ščavnici', 'Pomurska'),
  ('Slovenia', 'Tišina', 'Pomurska'),
  ('Slovenia', 'Turnišče', 'Pomurska'),
  ('Slovenia', 'Velika Polana', 'Pomurska'),
  ('Slovenia', 'Veržej', 'Pomurska'),
  ('Slovenia', 'Črenšovci', 'Pomurska'),
  ('Slovenia', 'Šalovci', 'Pomurska');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Bistrica ob Sotli', 'Savinjska'),
  ('Slovenia', 'Braslovče', 'Savinjska'),
  ('Slovenia', 'Celje', 'Savinjska'),
  ('Slovenia', 'Dobje', 'Savinjska'),
  ('Slovenia', 'Dobrna', 'Savinjska'),
  ('Slovenia', 'Gornji Grad', 'Savinjska'),
  ('Slovenia', 'Kozje', 'Savinjska'),
  ('Slovenia', 'Laško', 'Savinjska'),
  ('Slovenia', 'Ljubno', 'Savinjska'),
  ('Slovenia', 'Luče', 'Savinjska'),
  ('Slovenia', 'Mozirje', 'Savinjska'),
  ('Slovenia', 'Nazarje', 'Savinjska'),
  ('Slovenia', 'Podčetrtek', 'Savinjska'),
  ('Slovenia', 'Polzela', 'Savinjska'),
  ('Slovenia', 'Prebold', 'Savinjska'),
  ('Slovenia', 'Radeče', 'Savinjska'),
  ('Slovenia', 'Rečica ob Savinji', 'Savinjska'),
  ('Slovenia', 'Rogatec', 'Savinjska'),
  ('Slovenia', 'Rogaška Slatina', 'Savinjska'),
  ('Slovenia', 'Slovenske Konjice', 'Savinjska'),
  ('Slovenia', 'Solčava', 'Savinjska'),
  ('Slovenia', 'Tabor', 'Savinjska'),
  ('Slovenia', 'Velenje', 'Savinjska'),
  ('Slovenia', 'Vitanje', 'Savinjska'),
  ('Slovenia', 'Vojnik', 'Savinjska'),
  ('Slovenia', 'Vransko', 'Savinjska'),
  ('Slovenia', 'Zreče', 'Savinjska'),
  ('Slovenia', 'Šentjur', 'Savinjska'),
  ('Slovenia', 'Šmarje pri Jelšah', 'Savinjska'),
  ('Slovenia', 'Šmartno ob Paki', 'Savinjska'),
  ('Slovenia', 'Šoštanj', 'Savinjska'),
  ('Slovenia', 'Štore', 'Savinjska'),
  ('Slovenia', 'Žalec', 'Savinjska');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Brežice', 'Spodnjeposavska'),
  ('Slovenia', 'Kostanjevica na Krki', 'Spodnjeposavska'),
  ('Slovenia', 'Krško', 'Spodnjeposavska'),
  ('Slovenia', 'Sevnica', 'Spodnjeposavska');
insert into gadm1_map (country, unit, adm1) values
  ('Slovenia', 'Hrastnik', 'Zasavska'),
  ('Slovenia', 'Trbovlje', 'Zasavska'),
  ('Slovenia', 'Zagorje ob Savi', 'Zasavska');
insert into gadm1_adm1 (country, adm1) values
  ('Azerbaijan', 'Absheron'),
  ('Azerbaijan', 'Aran'),
  ('Azerbaijan', 'Daglig-Shirvan'),
  ('Azerbaijan', 'Ganja-Qazakh'),
  ('Azerbaijan', 'Kalbajar-Lachin'),
  ('Azerbaijan', 'Lankaran'),
  ('Azerbaijan', 'Nakhchivan'),
  ('Azerbaijan', 'Quba-Khachmaz'),
  ('Azerbaijan', 'Shaki-Zaqatala'),
  ('Azerbaijan', 'Yukhari-Karabakh'),
  ('Kosovo', 'Gnjilane'),
  ('Kosovo', 'Kosovska Mitrovica'),
  ('Kosovo', 'Pećki'),
  ('Kosovo', 'Pristina'),
  ('Kosovo', 'Prizren'),
  ('Kosovo', 'Uroševac'),
  ('Kosovo', 'Đakovica'),
  ('Latvia', 'Kurzeme'),
  ('Latvia', 'Latgale'),
  ('Latvia', 'Rīga'),
  ('Latvia', 'Vidzeme'),
  ('Latvia', 'Zemgale'),
  ('Lithuania', 'Alytaus apskritis'),
  ('Lithuania', 'Kauno apskritis'),
  ('Lithuania', 'Klaipėdos apskritis'),
  ('Lithuania', 'Marijampolės apskritis'),
  ('Lithuania', 'Panevėžio apskritis'),
  ('Lithuania', 'Šiaulių apskritis'),
  ('Lithuania', 'Tauragės apskritis'),
  ('Lithuania', 'Telšių apskritis'),
  ('Lithuania', 'Utenos apskritis'),
  ('Lithuania', 'Vilniaus apskritis'),
  ('Malta', 'Għawdex'),
  ('Malta', 'Nofsinhar'),
  ('Malta', 'Tramuntana'),
  ('Malta', 'Xlokk'),
  ('Malta', 'Ċentrali'),
  ('Slovenia', 'Gorenjska'),
  ('Slovenia', 'Goriška'),
  ('Slovenia', 'Jugovzhodna Slovenija'),
  ('Slovenia', 'Koroška'),
  ('Slovenia', 'Notranjsko-kraška'),
  ('Slovenia', 'Obalno-kraška'),
  ('Slovenia', 'Osrednjeslovenska'),
  ('Slovenia', 'Podravska'),
  ('Slovenia', 'Pomurska'),
  ('Slovenia', 'Savinjska'),
  ('Slovenia', 'Spodnjeposavska'),
  ('Slovenia', 'Zasavska');

-- 3. The adm1s. A row that has the name already becomes the valid adm1 (binary comparison: Riga without its macron
--    is not the row); the others are new rows, their other columns as the country's first valid row has them.
update geolocale g join gadm1_adm1 d on g.parent=d.country and binary g.name = binary d.adm1
  set g.is_valid=1, g.valid_name=null where g.georank='adm1';
insert into geolocale (name, georank, is_valid, parent, region, subregion, country, bioregion, alt_bioregion, source)
  select d.adm1, 'adm1', 1, s.parent, s.region, s.subregion, s.country, s.bioregion, s.alt_bioregion, 'gadm1_20261206'
  from gadm1_adm1 d
  join (select parent, min(id) id from geolocale where georank='adm1' and is_valid=1 group by parent) f on f.parent=d.country
  join geolocale s on s.id=f.id
  where not exists (select 1 from geolocale y where y.georank='adm1' and y.parent=d.country and binary y.name = binary d.adm1);

-- 4. The units are adm2s of their adm1 (only rows that were valid; another name of a unit keeps pointing at it).
update geolocale g join gadm1_map m on g.parent=m.country and binary g.name = binary m.unit
  set g.is_valid=0, g.valid_name=m.adm1, g.source='adm2' where g.georank='adm1' and g.is_valid=1;

-- 5. Old rows that name an adm1 itself (Lithuania's "... County" rows pointed at a municipality; Gozo at nothing).
update geolocale set valid_name='Alytaus apskritis' where georank='adm1' and parent='Lithuania' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Alytus County');
update geolocale set valid_name='Kauno apskritis' where georank='adm1' and parent='Lithuania' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Kaunas County');
update geolocale set valid_name='Klaipėdos apskritis' where georank='adm1' and parent='Lithuania' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Klaipeda County', 'Klaipėda County');
update geolocale set valid_name='Marijampolės apskritis' where georank='adm1' and parent='Lithuania' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Marijampole County', 'Marijampolė County');
update geolocale set valid_name='Panevėžio apskritis' where georank='adm1' and parent='Lithuania' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Panevezys County');
update geolocale set valid_name='Šiaulių apskritis' where georank='adm1' and parent='Lithuania' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Siauliai County', 'Šiauliai County');
update geolocale set valid_name='Tauragės apskritis' where georank='adm1' and parent='Lithuania' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Taurage County', 'Tauragė County');
update geolocale set valid_name='Telšių apskritis' where georank='adm1' and parent='Lithuania' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Telsiai County', 'Telšiai County');
update geolocale set valid_name='Utenos apskritis' where georank='adm1' and parent='Lithuania' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Utena County');
update geolocale set valid_name='Vilniaus apskritis' where georank='adm1' and parent='Lithuania' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Vilnius County');
update geolocale set valid_name='Għawdex' where georank='adm1' and parent='Malta' and is_valid=0 and ifnull(source,'')<>'adm2' and name in ('Gozo');

-- 6. Specimens under a unit, or under another name of one (Klaipeda): adm1 = the unit's adm1, adm2 = the unit's own
--    name (Brian Fisher, 2026-12-06: the unit in the Adm1 column is the adm2 whatever the file's adm2 holds).
update specimen s join geolocale g on g.georank='adm1' and g.parent=s.country and g.name=s.adm1
  join geolocale u on u.georank='adm1' and u.parent=s.country and u.source='adm2' and binary u.name = binary if(ifnull(g.source,'')='adm2', g.name, g.valid_name)
  set s.adm2=u.name, s.adm1=u.valid_name where s.country in ('Azerbaijan', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia') and (g.is_valid=0);

-- 7. Checks.
--    a. The valid adm1s of each country. Expected: Azerbaijan 10, Kosovo 7, Latvia 5, Lithuania 10, Malta 5, Slovenia 12.
select parent, count(*) valid_adm1s from geolocale where georank='adm1' and parent in ('Azerbaijan', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia') and is_valid=1 group by parent;
--    b. Valid rows that are not one of the adm1s of this file. Expected: no rows (a row here is a unit the file misses).
select g.parent, g.name from geolocale g where g.georank='adm1' and g.parent in ('Azerbaijan', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia') and g.is_valid=1
  and not exists (select 1 from gadm1_adm1 d where d.country=g.parent and binary d.adm1 = binary g.name);
--    c. The adm2 rows of each country. Expected: Azerbaijan 73, Kosovo 37, Latvia 65, Lithuania 60, Malta 61, Slovenia 211.
select parent, count(*) adm2_rows, count(distinct valid_name) adm1s from geolocale where georank='adm1' and parent in ('Azerbaijan', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia') and source='adm2' group by parent;
--    d. Units of the file that no row had. Expected: no rows (a row here is a misspelled unit).
select m.country, m.unit from gadm1_map m where not exists (select 1 from geolocale g where g.georank='adm1' and g.parent=m.country and binary g.name = binary m.unit and g.source='adm2');
--    e. Specimens. Expected: every adm1 is one of the new adm1s or empty; a specimen that had a unit has it as adm2.
select country, adm1, adm2, count(*) n from specimen where country in ('Azerbaijan', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia') group by 1,2,3 order by 1, 4 desc;
--    f. Specimens whose adm1 is not a valid adm1. Expected: no rows.
select s.country, s.adm1, count(*) n from specimen s where s.country in ('Azerbaijan', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia') and s.adm1 is not null and s.adm1<>''
  and not exists (select 1 from geolocale v where v.georank='adm1' and v.parent=s.country and v.is_valid=1 and binary v.name = binary s.adm1) group by 1,2;

-- Rollback (three statements, then reload the places):
--   update geolocale g join place_six_gadm1_bak_20261206 b on b.id=g.id
--     set g.is_valid=b.is_valid, g.valid_name=b.valid_name, g.source=b.source;
--   delete from geolocale where georank='adm1' and parent in ('Azerbaijan', 'Kosovo', 'Latvia', 'Lithuania', 'Malta', 'Slovenia') and source='gadm1_20261206';
--   update specimen s join place_six_gadm1_spec_20261206 b on b.code=s.code set s.adm1=b.adm1, s.adm2=b.adm2;
