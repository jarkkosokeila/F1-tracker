# F1 Race Selector + Track Display — Design

## Goal

On app open, fetch the 2026 race calendar from the OpenF1 REST API, parse each
meeting into a `Race`, keep only Grand Prix events, and let the user pick a race
to see its circuit drawing (local SVG) plus race details.

## Context

- Vaadin Flow (v25) + Spring Boot app. Single `MainView` at route `""`.
- 24 track SVGs in `src/main/resources/META-INF/resources/tracks/`, served at
  `/tracks/<file>.svg`.
- OpenF1 endpoint `GET https://api.openf1.org/v1/meetings?year=2026` returns all
  2026 meetings. Base URL lives in `application.properties` as
  `f1-api-url=https://api.openf1.org/v1/`.
- Verified: every one of the 24 SVGs corresponds to a 2026 Grand Prix. The
  `circuit_short_name`/`location` fields do NOT always match the SVG filenames
  (Bahrain=`Sakhir`, Monaco=`Monte Carlo`, Singapore=`Marina Bay`/`Singapore`,
  Abu Dhabi=`Yas Marina Circuit`). The integer `circuit_key` is stable and maps
  cleanly to every SVG, so it is the join key.

## Components

### `Race` (record)

Parsed from the JSON with `@JsonNaming(SnakeCaseStrategy)` +
`@JsonIgnoreProperties(ignoreUnknown = true)`. Fields: `meetingKey`,
`meetingName`, `meetingOfficialName`, `location`, `countryKey`, `countryCode`,
`countryName`, `countryFlag`, `circuitKey`, `circuitShortName`, `circuitType`,
`circuitInfoUrl`, `circuitImage`, `gmtOffset`, `dateStart` (OffsetDateTime),
`dateEnd` (OffsetDateTime), `year`, `isCancelled`.

Helpers:
- `isGrandPrix()` — `meetingName` lowercased contains `"grand prix"`.
- `trackSvgPath()` — resolves the SVG via `Track.byCircuitKey(circuitKey)`,
  returning e.g. `"tracks/melbourne-2.svg"`, or empty string if unmapped.

### `Track` enum

Repurposed as the `circuit_key → SVG` mapping table. Each constant carries a
display name, SVG filename, and the verified `circuitKey`. Adds
`static Optional<Track> byCircuitKey(int)`.

### `RaceService` (`@Service`)

Wraps a Spring `RestClient` built with base URL from `f1-api-url`.
`fetchGrandPrixRaces()` GETs `meetings?year=2026`, deserializes to `Race[]`,
filters by `isGrandPrix()`, sorts by `dateStart`, returns the list. Throws on
HTTP/parse failure (caller handles).

### `MainView` (updated)

Constructor-injects `RaceService`, fetches on load.
- `ComboBox<Race>` labeled by `meetingName`, placeholder "Select a race".
- On selection, a `HorizontalLayout` shows:
  - the track SVG `Image` (`trackSvgPath()`), max ~500px, and
  - a details panel: official name, location + country (with `countryFlag`
    image), formatted start/end dates.
- Cleared selection hides both. API/parse failure → `Notification`, empty
  ComboBox, no crash. Unmapped circuit → image hidden, details still shown.

## Data Flow

App open → `RaceService.fetchGrandPrixRaces()` → `RestClient` GET
`f1-api-url + meetings?year=2026` → `Race[]` → filter Grand Prix → sort by date →
`ComboBox`. Select → `Race` → SVG `Image` src + details panel.

## Error Handling

- API/parse failure: caught in `MainView`, `Notification` shown, ComboBox empty.
- Unmapped `circuit_key`: `trackSvgPath()` empty → image hidden, details shown.

## Testing (no network, no new deps)

- `RaceTest` — deserialize the sample meeting JSON; assert key fields,
  `trackSvgPath()` == `"tracks/melbourne-2.svg"`, and `isGrandPrix()` true for a
  GP / false for "Pre-Season Testing".
- `TrackTest` (existing) — every `Track` SVG file exists on disk.

## Scope / YAGNI

Year hardcoded to 2026 in code. No caching layer, no schedule/refresh, no
session info, no map of circuit_info_url. Just fetch → filter → select → show.
