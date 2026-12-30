# ✈️ SKYTRACE

**The World Above, Live.**

SKYTRACE is a modern, native Android aviation tracking application built from scratch with **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM**, **Room**, **Retrofit**, and **osmdroid**. It tracks genuine aircraft in real time using the **OpenSky Network** REST API and pairs live traffic with **OurAirports** public-domain airport and runway data.

---

## Features

- **Home Aviation Dashboard** — Branded radar-inspired header, live status indicator (`LIVE` / `DELAYED` / `OFFLINE`), interactive world radar preview plotting real OpenSky coordinates, dataset statistics, nearby aircraft sorted by device distance, featured international airports with real photos, recent activity, and expandable aviation briefing cards.
- **Interactive Live World Map** — Full-screen pan/zoom `osmdroid` map with:
  - 5 tile layers: **Dark Radar**, **Light Canvas**, **Standard OSM**, **Terrain**, and **Satellite**
  - Rotated vector aircraft silhouettes colored by altitude band and ground status
  - Screen-space marker clustering at lower zoom levels
  - Toggleable airport beacons layer
  - Geographic search (local OurAirports matches + OpenStreetMap Nominatim)
  - Aircraft filters (airborne/ground, altitude bands, callsign/ICAO24/country)
  - Current location button, manual viewport refresh, global snapshot fetch, and flight track overlay
  - Last update timestamp & remaining OpenSky credit readout
- **Explore Hub (Search · Statistics · Favourites)** —
  - **Search**: Instant local cache search by callsign/ICAO24/country plus direct OpenSky API lookup for exact 6-hex ICAO24 addresses, search history, clear search, and empty states.
  - **Statistics**: Real counts computed strictly from retrieved OpenSky state vectors (dataset scope & UTC timestamp clearly displayed, airborne vs ground ratio, average altitude, peak speed, altitude band distribution, top origin countries).
  - **Favourites**: Locally persisted Room database for saved aircraft (with per-aircraft alert toggle) and saved airports.
- **Airport Explorer** — Ships with **1,171 verified public-domain airports** and **1,947 real runways** from [OurAirports](https://ourairports.com/data/), supports live CSV re-sync, continent filtering, search by name/city/country/IATA/ICAO, and loads real airport photographs and summaries from the Wikipedia REST API.
- **Aircraft & Airport Detail Pages** — Full telemetry panel with animated compass heading dial, vertical speed indicator, tap-to-copy coordinates, squawk code, position source, category, mini-map, live track loader, and explicit `"Unavailable"` states instead of invented values.
- **Background Notifications & Preferences** — Optional `WorkManager` periodic checks for saved aircraft airborne/ground status changes, runtime Android 13+ notification permission flow, and a test notification button.
- **Settings** — Light / Dark / System themes, Altitude (`ft`/`m`), Speed (`kt`/`km/h`/`mph`/`m/s`), Distance (`nm`/`km`/`mi`), refresh interval, default regional vs global scope, optional OpenSky OAuth2 credentials (stored locally on device, excluded from cloud backup), cache clearing, privacy info, and attribution.

---

## Tech Stack & Architecture

- **Language & UI**: Kotlin 2.0, Jetpack Compose (BOM 2024.12), Material 3
- **Architecture**: MVVM + Repository Pattern (`AppContainer` dependency graph)
- **Networking**: Retrofit 2, OkHttp 4, Gson (with safe 18-field OpenSky state vector parsing & HTTP 429 rate-limit backoff)
- **Persistence**: Room Database (aircraft cache, favourites, search history, airports, runways) + DataStore Preferences
- **Maps & Images**: osmdroid 6.1.20 (no proprietary map API key required), Coil Compose
- **Location & Background Work**: Google Play Services Location, AndroidX WorkManager
- **Minimum SDK**: Android 8.0 (API 26) · **Target/Compile SDK**: 35

---

## OpenSky Network API & Credentials

SKYTRACE works out of the box using OpenSky Network's anonymous tier (400 credits/day per IP). By default, regional viewport bounding-box requests are used to conserve API credits.

To unlock higher rate limits via OAuth2 client credentials:
1. Create a free account on [OpenSky Network](https://opensky-network.org/) and generate an API client (`client_id` & `client_secret`).
2. Open **Settings → OpenSky Network API → Add OAuth2 Keys** inside the app.
3. Credentials are stored strictly in app-private storage on your phone and excluded from backup. Never commit credentials to source control.

---

## Building with GitHub Actions

This repository includes `.github/workflows/android.yml`, which automatically builds the debug APK on every push, pull request, or manual run using JDK 17 and Gradle Wrapper, and publishes a downloadable APK artifact (`SKYTRACE-debug-apk`). Pushing a `v*` tag automatically creates a GitHub Release with `SKYTRACE-debug.apk` attached.

To build locally:
```bash
./gradlew assembleDebug
```

---

## Data Attribution

- **Live aircraft state vectors & tracks**: [OpenSky Network](https://opensky-network.org/) (REST API 1.4.0)
- **Airports & runways**: [OurAirports](https://ourairports.com/data/) (Public Domain)
- **Map tiles & geocoding**: OpenStreetMap contributors, CARTO, OpenTopoMap, Esri World Imagery
- **Airport photographs & summaries**: Wikimedia Commons / Wikipedia REST API

*SKYTRACE never generates fake aircraft positions or fabricated statistics.*
