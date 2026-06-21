# Live Driver Tracking — Design

Date: 2026-06-21
Status: Approved

## Goal

Add a feature that animates a driver's position around the selected race's
circuit, using live position data from the OpenF1 `/location` endpoint. A **Play**
button starts playback for the currently selected race. Initially only driver
number 1 is tracked; the design leaves room to add more drivers later.

## User-facing behavior

- A **Play/Stop** toggle button and a **speed selector** sit next to the existing
  race `ComboBox`.
- Controls are disabled until a race with a mapped track SVG is selected.
- On **Play**, the driver-1 dot animates smoothly around the selected circuit's
  SVG, starting from the race session start time, at the chosen speed.
- **Stop**, end of session, or selecting a different race halts playback.
- Races with no available session/location data show a `Notification`:
  "No tracking data available yet."

## Data flow

1. **Resolve the session.** For the selected `Race`, fetch
   `/sessions?meeting_key={meetingKey}&session_name=Race`, yielding `session_key`,
   `date_start`, `date_end`. We key on `meeting_key` (the `Race` record already has
   it) rather than `country_name`, because country alone is ambiguous for the
   three US races.
2. **Establish coordinate bounds.** Fetch the first ~2 minutes of driver-1
   location once upfront (≈1.3 laps at Catalunya) to compute a stable bounding box
   of the location data before playback starts.
3. **Stream location batches.** Fetch driver-1 location in one-minute race-time
   windows via `/location?session_key={key}&driver_number=1&date>{from}&date<{to}`.
4. **Animate.** A client-side web component interpolates between the irregular
   (~3–4 Hz) samples and animates the dot with `requestAnimationFrame`, scaled by
   the selected speed.
5. **Drive cadence from the client.** When the component's playback clock passes
   the halfway point of the current batch, it calls the server
   (`@ClientCallable requestNextBatch()`) to fetch the next minute. Because the
   request originates from a client event, the server can push the batch within
   the same round-trip — no `@Push` required.

## Backend

New records (same Jackson snake_case + `@JsonIgnoreProperties` pattern as `Race`):

- `Session(long sessionKey, OffsetDateTime dateStart, OffsetDateTime dateEnd, …)`
- `LocationSample(double x, double y, OffsetDateTime date, int driverNumber, …)`

New `TrackingService` (sibling of `RaceService`, sharing the `RestClient` and
`f1-api-url` base URL):

- `Optional<Session> findRaceSession(int meetingKey)`
- `List<LocationSample> fetchLocations(long sessionKey, int driverNumber, Instant from, Instant to)`

`fetchLocations` builds the `date>` / `date<` query parameters and returns samples
sorted by `date`.

## Frontend web component (`track-map`)

- A Lit/TypeScript component in `src/main/frontend`, wrapped by a Flow `TrackMap`
  component (`@Tag` / `@JsModule`).
- Inlines the track SVG into its shadow DOM, reads the track path's `getBBox()` in
  the browser, and injects an SVG `<circle>` (the driver dot, labeled "1",
  Red Bull navy) that shares the SVG's coordinate system.
- Server → client API: `loadTrack(svgPath, calibration)`, `startPlayback(speed)`,
  `pushBatch(json)`, `stop()`.
- Client → server API: `@ClientCallable requestNextBatch()`.

## Coordinate transform

The hand-traced SVGs and OpenF1 metric `x,y` data are in different coordinate
systems (scale, rotation, possible mirroring). The dot must sit on the drawn track
line.

Approach (computed client-side):

1. Fit the location-data bounding box onto the SVG track path's `getBBox()`
   (uniform scale + translate).
2. Apply a per-circuit calibration `{rotationQuarterTurns, flipX, flipY}` to
   correct orientation/mirroring.

The calibration lives on the `Track` enum and defaults to identity (plain
bbox-fit). Catalunya is tuned by eye for the demo; other circuits use best-effort
bbox-fit until individually calibrated.

Stable bounds come from the upfront ~2-minute fetch (step 2 of the data flow) so
the fit does not shift as data streams in.

## Playback controls & states

- The button toggles **Play ⇄ Stop**.
- Speed `Select`: `1×`, `4×`, `10×`; default `6×`. Prefetch (halfway) logic scales
  proportionally with speed.
- Both controls disabled until a race with a mapped SVG is selected.
- Selecting a different race, pressing Stop, or reaching session end halts the
  animation and resets the dot.

## Error handling

- No session found, or empty location data → `Notification`
  "No tracking data available yet."; controls return to idle.
- OpenF1 HTTP/parse errors surface as a `Notification` (consistent with the
  existing race-load error handling in `MainView`).

## Testing

- Unit tests for `Session` / `LocationSample` JSON parsing.
- `TrackingService`: URL construction (`meeting_key`, `date>`/`date<` windows) and
  sample filtering/sorting, with a mocked `RestClient`.
- `Track` calibration lookup.
- Coordinate transform extracted into a pure TypeScript function with a small unit
  test (bbox-fit + rotation/flip).
- Browser animation itself is verified manually.

## Future extension

Batches are keyed by `driver_number` and the component holds a set of dots, so
adding more drivers is a matter of requesting additional driver numbers and
supplying their team colors. Only `#1` is requested for now.
