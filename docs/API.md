# AntWeb API

AntWeb's public API is **version 4**. It is read-only and answers in JSON (or newline-delimited JSON
with `ndjson=true`). **Every data request needs a free API key** (since 23 December 2026, decided by
Brian Fisher): register at https://www.antweb.org/apiKey.do (it takes a minute, no AntWeb account) and
send the key in the `X-API-Key` header. A data request without a key gets no data but HTTP 401:

```json
{"error": "api_key_required",
 "message": "The AntWeb API needs a free key. Register at https://www.antweb.org/apiKey.do; it takes a minute. Send the key in the X-API-Key header.",
 "getAKey": "https://www.antweb.org/apiKey.do", "keyHeader": "X-API-Key", "documentation": "https://www.antweb.org/api.do"}
```

**Base URL:** `https://www.antweb.org/v4/` (this address itself answers without a key: status, routes, limits)
**Full documentation, with every parameter and example requests:** https://www.antweb.org/api.do
**How it works, keys, limits, the server settings:** [flows/api.md](flows/api.md), section "v4 and API keys".

Version 3.1 (`https://www.antweb.org/v3.1/`) ended when version 4 opened on 12 November 2026: its data
routes answer HTTP 410 with a signpost to version 4. The routes below have the same names in version 4;
the sections "Paging and limits" and after describe version 3.1 as it was and the server's `maxLimit` setting.

The older versions are retired and no longer served: v3 (`api.antweb.org/v3/`, its code removed
from this repository on 2026-10-19) and v2.

## Endpoints

| Endpoint | Returns |
|---|---|
| `/specimens` | Specimen records (filter by taxon, `specimenCode`, place, `bbox`, dates, elevation, caste, type status, museum and more) |
| `/geoSpecimens` | Specimens within `radius` km of `coords` |
| `/geoSpeciesStats` | Species statistics for a geolocale (`geolocaleName`) |
| `/taxa` | Taxa (filter by rank, status, fossil and so on) |
| `/distinctTaxa` | Distinct taxa of the specimens matching the filters |
| `/images` | Specimen images and their URLs |
| `/taxaImages` | Images grouped by taxon |
| `/measurements` | Specimen measurements |
| `/geolocales` | Regions, subregions, countries and adm1 (states, provinces) |
| `/geolocaleTaxa` | Taxa recorded in a geolocale |
| `/unimagedGeolocaleTaxa` | Taxa of a geolocale that have no images |
| `/bioregions` | Bioregions |
| `/bioregionTaxa` | Taxa recorded in a bioregion |

The routes are defined in `api/v3.1/api.py`. An unknown parameter is refused with a message that
suggests the nearest valid name (`tests/unit/test_api_params.py`).

## Licence

Images and data on AntWeb are licensed under CC BY 4.0 (Creative Commons Attribution 4.0 International,
https://creativecommons.org/licenses/by/4.0/); cite AntWeb and the photographer or collection (decision of
2026-10-29). Every reply carries the HTTP header `Link: <https://creativecommons.org/licenses/by/4.0/>; rel="license"`
(ndjson replies, errors and the `/` page too). Every JSON data reply also has a top-level `license` object:

```json
"license": {"name": "CC BY 4.0", "url": "https://creativecommons.org/licenses/by/4.0/",
            "citation": "Images and data on AntWeb are licensed under CC BY 4.0 (Creative Commons Attribution 4.0 International). Cite AntWeb and the photographer or collection."}
```

Error replies (`{"error": ...}`) have only the header. ndjson replies keep their format; the licence is in the header.

## Paging and limits

`limit` and `offset` page through large results. Since 2026-10-21 every endpoint returns at
most **500 records per request** (also with `ndjson=true`), until registered API keys arrive; it
was 10,000. Without `limit` a request gets up to 500. A request that asks for more gets 500, plus
this notice in the reply's `metaData` as `limitNotice` and in the `X-AntWeb-Limit-Notice` HTTP
header (ndjson replies have no metadata, only the header):

> Requests are limited to 500 records while AntWeb moves to registered API keys. For larger data
> needs contact antweb@antweb.org.

The notice is also given when no `limit` was asked for and the reply is full (500 records: there
may be more). `/geolocales`, `/bioregions` and `/geoSpeciesStats` used to ignore `limit` and
return everything; they now page like the others. Their counts (`geolocaleCount`, `bioregionCount`, `count`) are
for the page returned, not the total.

`/specimens` and `/geoSpecimens` are sorted by specimen code, so pages follow on without gaps or
overlap (unless specimens are uploaded between requests). The other record endpoints have no
fixed sort order (as before); when paging through them, de-duplicate on the record's name or id. Cloudflare also limits each address to 15
requests per 10 seconds on `/v3.1/`.

The cap is a server setting, not code: `maxLimit=<n>` in `etc/api-db.properties` (the API's own
settings file on the server, not in git), then `docker restart antweb_api_1`. Missing or invalid:
500. The API prints `API record limit per request: <n>` in its log at start.

Example:

```bash
curl "https://www.antweb.org/v3.1/specimens?genus=acanthognathus&limit=100&offset=200"
curl "https://www.antweb.org/v3.1/specimens?specimenCode=casent0922626"
curl "https://www.antweb.org/v3.1/specimens?caste=queen&genus=Tetramorium&limit=10&ndjson=true"
```

## Where it runs

The API is a Flask application in its own container (`antweb_api_1`, `docker/api/Dockerfile`),
reading the AntWeb database with a read-only login (`etc/api-db.properties` on the server).
Caddy sends `/v3.1/` requests on www.antweb.org to it; Cloudflare's challenge is switched off for
those paths so scripts can call the API.
