# Live Driver Tracking Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Animate driver #1's position around the selected race's circuit using live OpenF1 `/location` data, started by a Play button with a speed selector.

**Architecture:** A server-side `TrackingService` resolves the race session and fetches location samples in one-minute race-time windows. A client-side custom element (`track-map`) inlines the track SVG, computes a data→SVG coordinate transform in the browser, interpolates between the irregular samples, and animates a dot with `requestAnimationFrame`. The client drives the fetch cadence: when playback passes a batch's midpoint it calls back to the server (`@ClientCallable`) for the next minute, so no `@Push` is needed.

**Tech Stack:** Java 21, Spring Boot 4, Vaadin 25 Flow, Jackson 3 (`tools.jackson.*`), JUnit 5, plain TypeScript/JS custom element, Node for the transform unit test.

## Global Constraints

- Jackson 3: databind imports come from `tools.jackson.databind.*`; annotations from `com.fasterxml.jackson.annotation.*`. JSON is snake_case via `@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)` + `@JsonIgnoreProperties(ignoreUnknown = true)` (match the existing `Race` record).
- OpenF1 base URL comes from the `f1-api-url` property (already `https://api.openf1.org/v1/`); reuse the same `RestClient` pattern as `RaceService`.
- Tests run on JUnit Platform (`useJUnitPlatform()` already set). Run with `./gradlew test`.
- Track the driver with `driver_number = 1` only. Keep batch payloads keyed so more drivers can be added later, but request only #1.
- Speeds offered: 1×, 4×, 10×; default 4×.

---

### Task 1: `Session` record

**Files:**
- Create: `src/main/java/com/example/demo/Session.java`
- Test: `src/test/java/com/example/demo/SessionTest.java`

**Interfaces:**
- Produces: `record Session(long sessionKey, String sessionName, OffsetDateTime dateStart, OffsetDateTime dateEnd, int meetingKey)`

- [ ] **Step 1: Write the failing test**

```java
package com.example.demo;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SessionTest {

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    private static final String SAMPLE_JSON = """
            {
                "session_key": 11307,
                "session_name": "Race",
                "session_type": "Race",
                "date_start": "2026-06-14T13:00:00+00:00",
                "date_end": "2026-06-14T15:00:00+00:00",
                "meeting_key": 1280,
                "country_name": "Spain",
                "year": 2026
            }
            """;

    @Test
    void parsesSessionFields() throws Exception {
        Session session = objectMapper.readValue(SAMPLE_JSON, Session.class);

        assertEquals(11307L, session.sessionKey());
        assertEquals("Race", session.sessionName());
        assertEquals(OffsetDateTime.parse("2026-06-14T13:00:00+00:00"),
                session.dateStart());
        assertEquals(OffsetDateTime.parse("2026-06-14T15:00:00+00:00"),
                session.dateEnd());
        assertEquals(1280, session.meetingKey());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew test --tests "com.example.demo.SessionTest"`
Expected: FAIL — `Session` does not exist (compilation error).

- [ ] **Step 3: Write minimal implementation**

```java
package com.example.demo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.OffsetDateTime;

/**
 * A single session (e.g. the Race) from the OpenF1 {@code /sessions} endpoint.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@JsonIgnoreProperties(ignoreUnknown = true)
public record Session(
        long sessionKey,
        String sessionName,
        OffsetDateTime dateStart,
        OffsetDateTime dateEnd,
        int meetingKey) {
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew test --tests "com.example.demo.SessionTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/demo/Session.java src/test/java/com/example/demo/SessionTest.java
git commit -m "feat: add Session record for OpenF1 /sessions endpoint"
```

---

### Task 2: `LocationSample` record

**Files:**
- Create: `src/main/java/com/example/demo/LocationSample.java`
- Test: `src/test/java/com/example/demo/LocationSampleTest.java`

**Interfaces:**
- Produces: `record LocationSample(double x, double y, double z, OffsetDateTime date, int driverNumber, long sessionKey)`

- [ ] **Step 1: Write the failing test**

```java
package com.example.demo;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocationSampleTest {

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    private static final String SAMPLE_JSON = """
            {
                "x": 1234.5,
                "y": -678.0,
                "z": 12.0,
                "date": "2026-06-14T13:00:00.250+00:00",
                "driver_number": 1,
                "session_key": 11307,
                "meeting_key": 1280
            }
            """;

    @Test
    void parsesLocationFields() throws Exception {
        LocationSample sample = objectMapper.readValue(SAMPLE_JSON, LocationSample.class);

        assertEquals(1234.5, sample.x());
        assertEquals(-678.0, sample.y());
        assertEquals(1, sample.driverNumber());
        assertEquals(11307L, sample.sessionKey());
        assertEquals(OffsetDateTime.parse("2026-06-14T13:00:00.250+00:00"),
                sample.date());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew test --tests "com.example.demo.LocationSampleTest"`
Expected: FAIL — `LocationSample` does not exist.

- [ ] **Step 3: Write minimal implementation**

```java
package com.example.demo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.OffsetDateTime;

/**
 * A single car-position sample from the OpenF1 {@code /location} endpoint.
 * {@code x}/{@code y} are in a circuit-specific metric coordinate system.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@JsonIgnoreProperties(ignoreUnknown = true)
public record LocationSample(
        double x,
        double y,
        double z,
        OffsetDateTime date,
        int driverNumber,
        long sessionKey) {
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew test --tests "com.example.demo.LocationSampleTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/demo/LocationSample.java src/test/java/com/example/demo/LocationSampleTest.java
git commit -m "feat: add LocationSample record for OpenF1 /location endpoint"
```

---

### Task 3: `TrackingService.findRaceSession`

**Files:**
- Create: `src/main/java/com/example/demo/TrackingService.java`
- Test: `src/test/java/com/example/demo/TrackingServiceTest.java`

**Interfaces:**
- Consumes: `Session` (Task 1)
- Produces:
  - `TrackingService(RestClient restClient)` — package-private, for tests
  - `Optional<Session> findRaceSession(int meetingKey)`

**Note on testability:** `TrackingService` has a public `@Autowired` constructor that builds a `RestClient` from `f1-api-url`, and a package-private constructor that accepts a pre-built `RestClient` so tests can bind `MockRestServiceServer`.

- [ ] **Step 1: Write the failing test**

```java
package com.example.demo;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import org.springframework.http.MediaType;

class TrackingServiceTest {

    @Test
    void findRaceSessionRequestsByMeetingKeyAndReturnsSession() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.test/v1/");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(
                        "https://api.test/v1/sessions?meeting_key=1280&session_name=Race"))
                .andRespond(withSuccess("""
                        [{"session_key":11307,"session_name":"Race",
                          "date_start":"2026-06-14T13:00:00+00:00",
                          "date_end":"2026-06-14T15:00:00+00:00",
                          "meeting_key":1280}]
                        """, MediaType.APPLICATION_JSON));

        TrackingService service = new TrackingService(builder.build());

        Optional<Session> session = service.findRaceSession(1280);

        assertTrue(session.isPresent());
        assertEquals(11307L, session.get().sessionKey());
        server.verify();
    }

    @Test
    void findRaceSessionReturnsEmptyWhenNoSessions() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.test/v1/");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(
                        "https://api.test/v1/sessions?meeting_key=1280&session_name=Race"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        TrackingService service = new TrackingService(builder.build());

        assertTrue(service.findRaceSession(1280).isEmpty());
        server.verify();
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew test --tests "com.example.demo.TrackingServiceTest"`
Expected: FAIL — `TrackingService` does not exist.

- [ ] **Step 3: Write minimal implementation**

```java
package com.example.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.Optional;

/**
 * Fetches race session metadata and driver location data from the OpenF1 API.
 */
@Service
public class TrackingService {

    private final RestClient restClient;

    public TrackingService(@Value("${f1-api-url}") String apiBaseUrl) {
        this(RestClient.create(apiBaseUrl));
    }

    TrackingService(RestClient restClient) {
        this.restClient = restClient;
    }

    /** Finds the Race session for a meeting, if one exists. */
    public Optional<Session> findRaceSession(int meetingKey) {
        Session[] sessions = restClient.get()
                .uri("sessions?meeting_key={mk}&session_name=Race", meetingKey)
                .retrieve()
                .body(Session[].class);

        if (sessions == null) {
            return Optional.empty();
        }
        return Arrays.stream(sessions).findFirst();
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew test --tests "com.example.demo.TrackingServiceTest"`
Expected: PASS (both tests).

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/demo/TrackingService.java src/test/java/com/example/demo/TrackingServiceTest.java
git commit -m "feat: add TrackingService.findRaceSession"
```

---

### Task 4: `TrackingService.fetchLocations`

**Files:**
- Modify: `src/main/java/com/example/demo/TrackingService.java`
- Test: `src/test/java/com/example/demo/TrackingServiceTest.java` (add method)

**Interfaces:**
- Consumes: `LocationSample` (Task 2)
- Produces: `List<LocationSample> fetchLocations(long sessionKey, int driverNumber, Instant from, Instant to)`
  - Builds `location?session_key=…&driver_number=…&date>…&date<…` with the `>`/`<` operators percent-encoded (`%3E`/`%3C`) and timestamps formatted `yyyy-MM-dd'T'HH:mm:ss` at UTC. Returns samples sorted by `date`.

- [ ] **Step 1: Write the failing test (add to `TrackingServiceTest`)**

```java
    @Test
    void fetchLocationsBuildsEncodedDateWindowAndSortsByDate() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.test/v1/");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.test/v1/location?session_key=11307"
                        + "&driver_number=1"
                        + "&date%3E2026-06-14T13:00:00"
                        + "&date%3C2026-06-14T13:01:00"))
                .andRespond(withSuccess("""
                        [{"x":2.0,"y":2.0,"date":"2026-06-14T13:00:00.500+00:00",
                          "driver_number":1,"session_key":11307},
                         {"x":1.0,"y":1.0,"date":"2026-06-14T13:00:00.100+00:00",
                          "driver_number":1,"session_key":11307}]
                        """, MediaType.APPLICATION_JSON));

        TrackingService service = new TrackingService(builder.build());

        java.util.List<LocationSample> samples = service.fetchLocations(
                11307L, 1,
                java.time.Instant.parse("2026-06-14T13:00:00Z"),
                java.time.Instant.parse("2026-06-14T13:01:00Z"));

        assertEquals(2, samples.size());
        // sorted ascending by date: the 0.100 sample comes first
        assertEquals(1.0, samples.get(0).x());
        assertEquals(2.0, samples.get(1).x());
        server.verify();
    }
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew test --tests "com.example.demo.TrackingServiceTest"`
Expected: FAIL — `fetchLocations` not defined.

- [ ] **Step 3: Write minimal implementation (add to `TrackingService`)**

Add imports at the top:

```java
import java.net.URI;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
```

Add the formatter constant and method:

```java
    private static final DateTimeFormatter API_DATE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss").withZone(ZoneOffset.UTC);

    /**
     * Fetches one driver's location samples within a time window, sorted by date.
     * The OpenF1 {@code date>}/{@code date<} operators are sent percent-encoded.
     */
    public List<LocationSample> fetchLocations(long sessionKey, int driverNumber,
                                               Instant from, Instant to) {
        URI uri = URI.create("location?session_key=" + sessionKey
                + "&driver_number=" + driverNumber
                + "&date%3E" + API_DATE.format(from)
                + "&date%3C" + API_DATE.format(to));

        LocationSample[] samples = restClient.get()
                .uri(uri)
                .retrieve()
                .body(LocationSample[].class);

        if (samples == null) {
            return List.of();
        }
        return Arrays.stream(samples)
                .sorted(Comparator.comparing(LocationSample::date,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew test --tests "com.example.demo.TrackingServiceTest"`
Expected: PASS (all three tests).

- [ ] **Step 5: Verify against the live API (manual)**

Run in a browser or curl (replace with a real past session_key if 11307 has no data):
`https://api.openf1.org/v1/location?session_key=11307&driver_number=1&date%3E2024-05-26T13:00:00&date%3C2024-05-26T13:00:30`
Expected: a non-empty JSON array. If the API rejects `%3E`/`%3C`, retry with literal `>`/`<` and, if that works, switch the implementation to build the request via `restClient.get().uri(b -> b.path("location").query("session_key={s}&driver_number={d}&date>{f}&date<{t}").build(sessionKey, driverNumber, API_DATE.format(from), API_DATE.format(to)))` and update the test's expected URL to match.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/example/demo/TrackingService.java src/test/java/com/example/demo/TrackingServiceTest.java
git commit -m "feat: add TrackingService.fetchLocations with date-window query"
```

---

### Task 5: Location data helpers (bounding box, batch JSON, time window)

**Files:**
- Create: `src/main/java/com/example/demo/LocationData.java`
- Test: `src/test/java/com/example/demo/LocationDataTest.java`

**Interfaces:**
- Consumes: `LocationSample` (Task 2)
- Produces:
  - `record BoundingBox(double minX, double minY, double maxX, double maxY)`
  - `record TimeWindow(Instant from, Instant to)`
  - `static Optional<BoundingBox> boundingBox(List<LocationSample> samples)`
  - `static String toBatchJson(List<LocationSample> samples, OffsetDateTime sessionStart)` — `{"points":[{"x":..,"y":..,"t":<ms since sessionStart>}]}`
  - `static Optional<TimeWindow> nextWindow(Instant cursor, Instant end, Duration size)` — empty when `cursor` ≥ `end`; `to` is clamped to `end`.

- [ ] **Step 1: Write the failing test**

```java
package com.example.demo;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocationDataTest {

    private static LocationSample sample(double x, double y, String date) {
        return new LocationSample(x, y, 0, OffsetDateTime.parse(date), 1, 11307L);
    }

    @Test
    void boundingBoxSpansAllPoints() {
        List<LocationSample> samples = List.of(
                sample(10, -5, "2026-06-14T13:00:00+00:00"),
                sample(-2, 8, "2026-06-14T13:00:01+00:00"));

        LocationData.BoundingBox box = LocationData.boundingBox(samples).orElseThrow();

        assertEquals(-2, box.minX());
        assertEquals(-5, box.minY());
        assertEquals(10, box.maxX());
        assertEquals(8, box.maxY());
    }

    @Test
    void boundingBoxEmptyForNoSamples() {
        assertTrue(LocationData.boundingBox(List.of()).isEmpty());
    }

    @Test
    void toBatchJsonUsesMillisSinceSessionStart() {
        OffsetDateTime start = OffsetDateTime.parse("2026-06-14T13:00:00+00:00");
        List<LocationSample> samples = List.of(
                sample(1.5, 2.5, "2026-06-14T13:00:00+00:00"),
                sample(3.0, 4.0, "2026-06-14T13:00:00.250+00:00"));

        String json = LocationData.toBatchJson(samples, start);

        assertEquals(
                "{\"points\":[{\"x\":1.5,\"y\":2.5,\"t\":0},"
                        + "{\"x\":3.0,\"y\":4.0,\"t\":250}]}",
                json);
    }

    @Test
    void nextWindowClampsToEndAndStopsAtEnd() {
        Instant start = Instant.parse("2026-06-14T13:00:00Z");
        Instant end = Instant.parse("2026-06-14T13:00:40Z");

        LocationData.TimeWindow first =
                LocationData.nextWindow(start, end, Duration.ofMinutes(1)).orElseThrow();
        assertEquals(start, first.from());
        assertEquals(end, first.to()); // clamped: start+1min would exceed end

        Optional<LocationData.TimeWindow> none =
                LocationData.nextWindow(end, end, Duration.ofMinutes(1));
        assertTrue(none.isEmpty());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew test --tests "com.example.demo.LocationDataTest"`
Expected: FAIL — `LocationData` does not exist.

- [ ] **Step 3: Write minimal implementation**

```java
package com.example.demo;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;

/** Pure helpers for turning location samples into bounds, JSON, and windows. */
public final class LocationData {

    private LocationData() {
    }

    public record BoundingBox(double minX, double minY, double maxX, double maxY) {
    }

    public record TimeWindow(Instant from, Instant to) {
    }

    /** Bounding box of all samples; empty when there are none. */
    public static Optional<BoundingBox> boundingBox(List<LocationSample> samples) {
        if (samples.isEmpty()) {
            return Optional.empty();
        }
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        for (LocationSample s : samples) {
            minX = Math.min(minX, s.x());
            minY = Math.min(minY, s.y());
            maxX = Math.max(maxX, s.x());
            maxY = Math.max(maxY, s.y());
        }
        return Optional.of(new BoundingBox(minX, minY, maxX, maxY));
    }

    /**
     * Serializes samples to {@code {"points":[{"x":..,"y":..,"t":ms}]}} where
     * {@code t} is milliseconds since {@code sessionStart} (race-time clock).
     */
    public static String toBatchJson(List<LocationSample> samples,
                                     OffsetDateTime sessionStart) {
        StringJoiner points = new StringJoiner(",", "{\"points\":[", "]}");
        for (LocationSample s : samples) {
            long t = Duration.between(sessionStart.toInstant(), s.date().toInstant())
                    .toMillis();
            points.add("{\"x\":" + s.x() + ",\"y\":" + s.y() + ",\"t\":" + t + "}");
        }
        return points.toString();
    }

    /** Next window starting at {@code cursor}, clamped to {@code end}. */
    public static Optional<TimeWindow> nextWindow(Instant cursor, Instant end,
                                                  Duration size) {
        if (!cursor.isBefore(end)) {
            return Optional.empty();
        }
        Instant to = cursor.plus(size);
        if (to.isAfter(end)) {
            to = end;
        }
        return Optional.of(new TimeWindow(cursor, to));
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew test --tests "com.example.demo.LocationDataTest"`
Expected: PASS (all four tests).

> Note: `toBatchJson` relies on `double` rendering `1.5`/`3.0` exactly as in the asserts. The sample values are chosen to be exact in `Double.toString`. Keep test inputs to short decimals.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/demo/LocationData.java src/test/java/com/example/demo/LocationDataTest.java
git commit -m "feat: add LocationData helpers for bounds, batch JSON, windows"
```

---

### Task 6: Track calibration

**Files:**
- Modify: `src/main/java/com/example/demo/Track.java`
- Test: `src/test/java/com/example/demo/TrackTest.java` (add methods)

**Interfaces:**
- Produces:
  - `record Calibration(int rotationQuarterTurns, boolean flipX, boolean flipY)` with `Calibration IDENTITY = new Calibration(0, false, false)`
  - `Calibration getCalibration()` on `Track` — returns a tuned value for calibrated circuits, else `IDENTITY`.

**Note:** Calibration is held in a small static map so the 24 enum constants don't change. `BARCELONA` gets a starting value that is fine-tuned by eye in Task 10's manual verification.

- [ ] **Step 1: Write the failing test (add to `TrackTest`)**

```java
    @Test
    void barcelonaHasNonIdentityCalibration() {
        assertEquals(Track.BARCELONA.getCalibration(),
                Track.CALIBRATION_BARCELONA);
    }

    @Test
    void uncalibratedTrackUsesIdentity() {
        assertEquals(Track.Calibration.IDENTITY, Track.MONZA.getCalibration());
    }
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew test --tests "com.example.demo.TrackTest"`
Expected: FAIL — `getCalibration`, `Calibration`, `CALIBRATION_BARCELONA` do not exist.

- [ ] **Step 3: Write minimal implementation (add to `Track`)**

Add imports:

```java
import java.util.Map;
```

Add inside the enum body (after the existing methods):

```java
    /** How to orient location data onto this circuit's SVG before bbox-fit. */
    public record Calibration(int rotationQuarterTurns, boolean flipX, boolean flipY) {
        public static final Calibration IDENTITY = new Calibration(0, false, false);
    }

    /** Starting calibration for Barcelona; fine-tuned during manual verification. */
    static final Calibration CALIBRATION_BARCELONA = new Calibration(0, false, true);

    private static final Map<Track, Calibration> CALIBRATIONS = Map.of(
            BARCELONA, CALIBRATION_BARCELONA);

    /** Per-circuit orientation calibration; {@link Calibration#IDENTITY} if none. */
    public Calibration getCalibration() {
        return CALIBRATIONS.getOrDefault(this, Calibration.IDENTITY);
    }
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew test --tests "com.example.demo.TrackTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/demo/Track.java src/test/java/com/example/demo/TrackTest.java
git commit -m "feat: add per-circuit coordinate calibration to Track"
```

---

### Task 7: `TrackMap` Flow component

**Files:**
- Create: `src/main/java/com/example/demo/TrackMap.java`
- Test: `src/test/java/com/example/demo/TrackMapTest.java`

**Interfaces:**
- Consumes: `Track.Calibration` (Task 6)
- Produces:
  - `void setNextBatchHandler(Runnable handler)`
  - `void loadTrack(String svgPath, Track.Calibration calibration)`
  - `void setDataBounds(double minX, double minY, double maxX, double maxY)`
  - `void startPlayback(double speed)`
  - `void pushBatch(String batchJson)`
  - `void stop()`
  - `@ClientCallable void requestNextBatch()` — invokes the handler.

**Note:** The server→client methods use `getElement().callJsFunction(...)`, which only executes attached to a UI; the unit test exercises only the `@ClientCallable` → handler wiring (pure server logic).

- [ ] **Step 1: Write the failing test**

```java
package com.example.demo;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TrackMapTest {

    @Test
    void requestNextBatchInvokesHandler() {
        TrackMap map = new TrackMap();
        AtomicInteger calls = new AtomicInteger();
        map.setNextBatchHandler(calls::incrementAndGet);

        map.requestNextBatch();
        map.requestNextBatch();

        assertEquals(2, calls.get());
    }

    @Test
    void requestNextBatchWithNoHandlerDoesNotThrow() {
        new TrackMap().requestNextBatch();
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew test --tests "com.example.demo.TrackMapTest"`
Expected: FAIL — `TrackMap` does not exist.

- [ ] **Step 3: Write minimal implementation**

```java
package com.example.demo;

import com.vaadin.flow.component.ClientCallable;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JsModule;

/**
 * Flow wrapper around the {@code <track-map>} custom element. Pushes track and
 * location data to the browser, which handles interpolation and animation, and
 * receives a callback when the next batch of data is needed.
 */
@Tag("track-map")
@JsModule("./track-map.ts")
public class TrackMap extends Component {

    private Runnable nextBatchHandler = () -> {
    };

    public void setNextBatchHandler(Runnable handler) {
        this.nextBatchHandler = handler;
    }

    public void loadTrack(String svgPath, Track.Calibration calibration) {
        getElement().callJsFunction("loadTrack", svgPath,
                calibration.rotationQuarterTurns(),
                calibration.flipX(), calibration.flipY());
    }

    public void setDataBounds(double minX, double minY, double maxX, double maxY) {
        getElement().callJsFunction("setDataBounds", minX, minY, maxX, maxY);
    }

    public void startPlayback(double speed) {
        getElement().callJsFunction("startPlayback", speed);
    }

    public void pushBatch(String batchJson) {
        getElement().callJsFunction("pushBatch", batchJson);
    }

    public void stop() {
        getElement().callJsFunction("stop");
    }

    @ClientCallable
    public void requestNextBatch() {
        nextBatchHandler.run();
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew test --tests "com.example.demo.TrackMapTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/demo/TrackMap.java src/test/java/com/example/demo/TrackMapTest.java
git commit -m "feat: add TrackMap Flow component wrapping track-map element"
```

---

### Task 8: Coordinate transform (pure JS) + Node test

**Files:**
- Create: `src/main/frontend/track-transform.js`
- Test: `src/main/frontend/track-transform.test.mjs`

**Interfaces:**
- Produces: `export function computeProjector(dataBBox, svgBBox, calibration)` returning `{ project(x, y) => [sx, sy] }`.
  - `dataBBox`: `{ minX, minY, maxX, maxY }`
  - `svgBBox`: `{ x, y, width, height }`
  - `calibration`: `{ rotationQuarterTurns, flipX, flipY }`
  - Math: center data point, apply flipX/flipY, rotate CCW by `rotationQuarterTurns` quarter-turns (`(x,y) -> (-y,x)`), uniform-scale to fit the SVG path bbox (swapping width/height for odd rotations), translate to the SVG bbox centre, and negate Y (SVG y-axis points down).

- [ ] **Step 1: Write the failing test**

```js
import assert from 'node:assert/strict';
import { computeProjector } from './track-transform.js';

const data = { minX: 0, minY: 0, maxX: 100, maxY: 50 };
const svg = { x: 0, y: 0, width: 200, height: 200 };
const identity = { rotationQuarterTurns: 0, flipX: false, flipY: false };

const p = computeProjector(data, svg, identity);

// scale = min(200/100, 200/50) = 2; svg centre = (100, 100)
assert.deepEqual(p.project(50, 25), [100, 100]); // data centre -> svg centre
assert.deepEqual(p.project(100, 50), [200, 50]); // +50,+25 -> +100 x, -50 y
assert.deepEqual(p.project(0, 0), [0, 150]);     // -50,-25 -> -100 x, +50 y

// flipX mirrors X about the centre
const px = computeProjector(data, svg, { rotationQuarterTurns: 0, flipX: true, flipY: false });
assert.deepEqual(px.project(100, 50), [0, 50]);

console.log('track-transform tests passed');
```

- [ ] **Step 2: Run test to verify it fails**

Run: `node src/main/frontend/track-transform.test.mjs`
Expected: FAIL — cannot find module `./track-transform.js`.

- [ ] **Step 3: Write minimal implementation**

```js
/**
 * Builds a projector from circuit-metric data coordinates to SVG user units.
 *
 * @param {{minX:number,minY:number,maxX:number,maxY:number}} dataBBox
 * @param {{x:number,y:number,width:number,height:number}} svgBBox
 * @param {{rotationQuarterTurns:number,flipX:boolean,flipY:boolean}} calibration
 * @returns {{project: (x:number, y:number) => [number, number]}}
 */
export function computeProjector(dataBBox, svgBBox, calibration) {
  const cx = (dataBBox.minX + dataBBox.maxX) / 2;
  const cy = (dataBBox.minY + dataBBox.maxY) / 2;
  const dataW = dataBBox.maxX - dataBBox.minX;
  const dataH = dataBBox.maxY - dataBBox.minY;

  const r = ((calibration.rotationQuarterTurns % 4) + 4) % 4;
  const swap = r % 2 === 1;
  const effW = swap ? dataH : dataW;
  const effH = swap ? dataW : dataH;

  const scale = Math.min(svgBBox.width / effW, svgBBox.height / effH);
  const svgCx = svgBBox.x + svgBBox.width / 2;
  const svgCy = svgBBox.y + svgBBox.height / 2;

  return {
    project(x, y) {
      let dx = x - cx;
      let dy = y - cy;
      if (calibration.flipX) dx = -dx;
      if (calibration.flipY) dy = -dy;
      for (let i = 0; i < r; i++) {
        const nx = -dy;
        const ny = dx;
        dx = nx;
        dy = ny;
      }
      // SVG y-axis points down, so negate dy to keep "up" as up.
      return [svgCx + scale * dx, svgCy - scale * dy];
    },
  };
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `node src/main/frontend/track-transform.test.mjs`
Expected: prints `track-transform tests passed`, exit code 0.

> If `node` is not on PATH, use the Vaadin-managed Node, e.g.
> `~/.vaadin/node/node src/main/frontend/track-transform.test.mjs`.

- [ ] **Step 5: Commit**

```bash
git add src/main/frontend/track-transform.js src/main/frontend/track-transform.test.mjs
git commit -m "feat: add data->SVG coordinate projector with unit test"
```

---

### Task 9: `track-map` custom element (animation)

**Files:**
- Create: `src/main/frontend/track-map.ts`

**Interfaces:**
- Consumes: `computeProjector` from `./track-transform.js` (Task 8).
- Implements the element methods the Flow `TrackMap` (Task 7) calls: `loadTrack`, `setDataBounds`, `startPlayback`, `pushBatch`, `stop`. Calls `this.$server.requestNextBatch()` at each batch's midpoint.
- Batch JSON shape (from Task 5 `toBatchJson`): `{ "points": [ { "x": number, "y": number, "t": number(ms race-time) } ] }`.

**This task is verified manually in Task 10** (no automated browser test).

- [ ] **Step 1: Write the implementation**

```ts
import { computeProjector } from './track-transform.js';

interface Point { x: number; y: number; t: number; }
interface Projector { project(x: number, y: number): [number, number]; }

const SVG_NS = 'http://www.w3.org/2000/svg';

class TrackMap extends HTMLElement {
  private root = this.attachShadow({ mode: 'open' });
  private trackPath: SVGPathElement | null = null;
  private dot: SVGCircleElement | null = null;
  private svgBBox: { x: number; y: number; width: number; height: number } | null = null;
  private dataBBox: { minX: number; minY: number; maxX: number; maxY: number } | null = null;
  private calibration = { rotationQuarterTurns: 0, flipX: false, flipY: false };
  private projector: Projector | null = null;

  private points: Point[] = [];
  private speed = 1;
  private raceStartT = 0;           // race-time ms of first point seen
  private wallStart = 0;            // performance.now() at playback start
  private rafId = 0;
  private requestThreshold = Infinity; // race-time ms at which to ask for next batch
  private pendingRequest = false;

  // --- server -> client API ---------------------------------------------

  async loadTrack(svgPath: string, rotation: number, flipX: boolean, flipY: boolean) {
    this.calibration = { rotationQuarterTurns: rotation, flipX, flipY };
    const res = await fetch('/' + svgPath);
    const text = await res.text();
    const doc = new DOMParser().parseFromString(text, 'image/svg+xml');
    const svg = doc.documentElement as unknown as SVGSVGElement;
    this.root.replaceChildren(svg);

    // Main track outline = the path with the largest bounding box.
    const paths = Array.from(svg.querySelectorAll('path'));
    this.trackPath = paths.reduce((best, p) => {
      const a = p.getBBox();
      if (!best) return p;
      const b = best.getBBox();
      return a.width * a.height > b.width * b.height ? p : best;
    }, null as SVGPathElement | null);

    if (this.trackPath) {
      const b = this.trackPath.getBBox();
      this.svgBBox = { x: b.x, y: b.y, width: b.width, height: b.height };
    }

    this.dot = document.createElementNS(SVG_NS, 'circle');
    this.dot.setAttribute('r', '12');
    this.dot.setAttribute('fill', '#1e2a78'); // Red Bull navy
    this.dot.setAttribute('stroke', '#fff');
    this.dot.setAttribute('stroke-width', '3');
    this.dot.style.visibility = 'hidden';
    svg.appendChild(this.dot);

    this.rebuildProjector();
  }

  setDataBounds(minX: number, minY: number, maxX: number, maxY: number) {
    this.dataBBox = { minX, minY, maxX, maxY };
    this.rebuildProjector();
  }

  pushBatch(batchJson: string) {
    const batch = JSON.parse(batchJson) as { points: Point[] };
    if (!batch.points.length) return;
    this.points.push(...batch.points);
    this.points.sort((a, b) => a.t - b.t);
    // Ask again when playback reaches the midpoint of this newly added batch.
    const first = batch.points[0].t;
    const last = batch.points[batch.points.length - 1].t;
    this.requestThreshold = first + (last - first) / 2;
    this.pendingRequest = false;
  }

  startPlayback(speed: number) {
    this.speed = speed;
    if (!this.points.length) return;
    this.raceStartT = this.points[0].t;
    this.wallStart = performance.now();
    cancelAnimationFrame(this.rafId);
    this.tick();
  }

  stop() {
    cancelAnimationFrame(this.rafId);
    this.rafId = 0;
    this.points = [];
    this.requestThreshold = Infinity;
    this.pendingRequest = false;
    if (this.dot) this.dot.style.visibility = 'hidden';
  }

  // --- internals --------------------------------------------------------

  private rebuildProjector() {
    if (this.svgBBox && this.dataBBox) {
      this.projector = computeProjector(this.dataBBox, this.svgBBox, this.calibration);
    }
  }

  private tick = () => {
    const raceTime = this.raceStartT + (performance.now() - this.wallStart) * this.speed;

    if (!this.pendingRequest && raceTime >= this.requestThreshold) {
      this.pendingRequest = true;
      // @ts-ignore - $server is injected by Vaadin Flow for @ClientCallable
      this.$server?.requestNextBatch();
    }

    const pos = this.positionAt(raceTime);
    if (pos && this.projector && this.dot) {
      const [sx, sy] = this.projector.project(pos.x, pos.y);
      this.dot.setAttribute('cx', String(sx));
      this.dot.setAttribute('cy', String(sy));
      // Reveal the dot once it has a real position (loadTrack may resolve
      // after startPlayback, since loadTrack awaits a fetch).
      this.dot.style.visibility = 'visible';
    }

    this.rafId = requestAnimationFrame(this.tick);
  };

  /** Linearly interpolated position at a race-time, clamped to known points. */
  private positionAt(t: number): { x: number; y: number } | null {
    const pts = this.points;
    if (!pts.length) return null;
    if (t <= pts[0].t) return pts[0];
    if (t >= pts[pts.length - 1].t) return pts[pts.length - 1];
    // pts is small per batch window; linear scan is fine.
    for (let i = 1; i < pts.length; i++) {
      if (t <= pts[i].t) {
        const a = pts[i - 1];
        const b = pts[i];
        const f = (t - a.t) / (b.t - a.t || 1);
        return { x: a.x + (b.x - a.x) * f, y: a.y + (b.y - a.y) * f };
      }
    }
    return pts[pts.length - 1];
  }
}

customElements.define('track-map', TrackMap);
```

- [ ] **Step 2: Commit**

```bash
git add src/main/frontend/track-map.ts
git commit -m "feat: add track-map custom element with interpolated playback"
```

---

### Task 10: Wire controls into `MainView`

**Files:**
- Modify: `src/main/java/com/example/demo/MainView.java`

**Interfaces:**
- Consumes: `TrackingService` (Tasks 3–4), `LocationData` (Task 5), `Track`/`Track.Calibration` (Task 6), `TrackMap` (Task 7).

**Behavior:**
- Inject `RaceService` and `TrackingService`.
- Add a Play/Stop `Button` and a speed `Select<Integer>` (`1`, `4`, `10`; default `4`), plus a `TrackMap`.
- Controls are disabled until a race with a non-empty `trackSvgPath()` is selected; selecting a race or `null` calls `stopPlayback()`.
- On Play: resolve session → upfront 2-minute bounds fetch → `loadTrack` + `setDataBounds` → push first 1-minute batch → `startPlayback`. The `nextBatchHandler` streams subsequent 1-minute windows and calls `trackMap.stop()` when the session ends.
- The still `trackImage` is hidden during playback and restored on Stop.

- [ ] **Step 1: Replace `MainView.java` with the wired version**

```java
package com.example.demo;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.router.Route;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * The main view: pick a 2026 F1 Grand Prix, see its circuit and details, and
 * play back driver #1's live position around the track.
 */
@Route("")
public class MainView extends VerticalLayout {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final Duration BOUNDS_WINDOW = Duration.ofMinutes(2);
    private static final int DRIVER_NUMBER = 1;

    private final TrackingService trackingService;

    private final Image trackImage = new Image();
    private final VerticalLayout details = new VerticalLayout();
    private final HorizontalLayout raceDisplay = new HorizontalLayout();
    private final TrackMap trackMap = new TrackMap();
    private final Button playButton = new Button("▶ Play");
    private final Select<Integer> speedSelect = new Select<>();

    private Race currentRace;
    private boolean playing;

    // playback state
    private Session session;
    private Instant cursor;

    public MainView(RaceService raceService, TrackingService trackingService) {
        this.trackingService = trackingService;

        ComboBox<Race> raceSelect = new ComboBox<>("Race");
        raceSelect.setItemLabelGenerator(Race::meetingName);
        raceSelect.setPlaceholder("Select a race");
        raceSelect.setWidth("300px");

        try {
            raceSelect.setItems(raceService.fetchGrandPrixRaces());
        } catch (RuntimeException e) {
            Notification.show("Could not load races from the F1 API: " + e.getMessage());
        }

        speedSelect.setLabel("Speed");
        speedSelect.setItems(1, 4, 10);
        speedSelect.setValue(4);
        speedSelect.setItemLabelGenerator(s -> s + "×");
        speedSelect.setWidth("100px");

        playButton.addClickListener(e -> togglePlay());
        setControlsEnabled(false);

        trackMap.setNextBatchHandler(this::streamNextBatch);

        trackImage.setMaxWidth("500px");
        trackMap.getElement().getStyle().set("width", "500px").set("max-width", "500px");
        trackMap.setVisible(false);
        details.setPadding(false);
        details.setSpacing(false);

        raceDisplay.setVisible(false);
        raceDisplay.setAlignItems(FlexComponent.Alignment.START);
        raceDisplay.add(trackImage, trackMap, details);

        raceSelect.addValueChangeListener(event -> showRace(event.getValue()));

        HorizontalLayout controls = new HorizontalLayout(raceSelect, speedSelect, playButton);
        controls.setAlignItems(FlexComponent.Alignment.BASELINE);

        add(controls, raceDisplay);
    }

    private void showRace(Race race) {
        stopPlayback();
        this.currentRace = race;

        if (race == null) {
            raceDisplay.setVisible(false);
            setControlsEnabled(false);
            return;
        }

        String svgPath = race.trackSvgPath();
        boolean hasTrack = !svgPath.isEmpty();
        trackImage.setVisible(hasTrack);
        if (hasTrack) {
            trackImage.setSrc(svgPath);
            trackImage.setAlt(race.meetingName());
        }
        setControlsEnabled(hasTrack);

        details.removeAll();
        details.add(heading(race.meetingName()));
        if (race.meetingOfficialName() != null) {
            details.add(new Span(race.meetingOfficialName()));
        }
        details.add(countryRow(race));
        details.add(new Span("Start: " + format(race.dateStart())));
        details.add(new Span("End: " + format(race.dateEnd())));

        raceDisplay.setVisible(true);
    }

    private void togglePlay() {
        if (playing) {
            stopPlayback();
        } else {
            startPlayback();
        }
    }

    private void startPlayback() {
        if (currentRace == null) {
            return;
        }
        Optional<Session> found = trackingService.findRaceSession(currentRace.meetingKey());
        if (found.isEmpty()) {
            Notification.show("No tracking data available yet.");
            return;
        }
        this.session = found.get();
        Instant start = session.dateStart().toInstant();

        // Upfront bounds calibration from the first couple of minutes.
        List<LocationSample> boundsSamples = trackingService.fetchLocations(
                session.sessionKey(), DRIVER_NUMBER, start, start.plus(BOUNDS_WINDOW));
        Optional<LocationData.BoundingBox> bounds = LocationData.boundingBox(boundsSamples);
        if (bounds.isEmpty()) {
            Notification.show("No tracking data available yet.");
            return;
        }
        LocationData.BoundingBox b = bounds.get();

        Track.Calibration calibration = Track.byCircuitKey(currentRace.circuitKey())
                .map(Track::getCalibration)
                .orElse(Track.Calibration.IDENTITY);

        trackImage.setVisible(false);
        trackMap.setVisible(true);
        trackMap.loadTrack(currentRace.trackSvgPath(), calibration);
        trackMap.setDataBounds(b.minX(), b.minY(), b.maxX(), b.maxY());

        this.cursor = start;
        this.playing = true;
        playButton.setText("■ Stop");

        streamNextBatch();                 // push the first 1-minute window
        trackMap.startPlayback(speedSelect.getValue());
    }

    /** Fetches and pushes the next race-time window, or stops at session end. */
    private void streamNextBatch() {
        if (!playing || session == null) {
            return;
        }
        Instant end = session.dateEnd().toInstant();
        Optional<LocationData.TimeWindow> window =
                LocationData.nextWindow(cursor, end, WINDOW);
        if (window.isEmpty()) {
            trackMap.stop();
            return;
        }
        LocationData.TimeWindow w = window.get();
        List<LocationSample> samples = trackingService.fetchLocations(
                session.sessionKey(), DRIVER_NUMBER, w.from(), w.to());
        cursor = w.to();
        trackMap.pushBatch(LocationData.toBatchJson(samples, session.dateStart()));
    }

    private void stopPlayback() {
        if (playing) {
            trackMap.stop();
        }
        playing = false;
        session = null;
        cursor = null;
        trackMap.setVisible(false);
        trackImage.setVisible(currentRace != null && !currentRace.trackSvgPath().isEmpty());
        playButton.setText("▶ Play");
    }

    private void setControlsEnabled(boolean enabled) {
        playButton.setEnabled(enabled);
        speedSelect.setEnabled(enabled);
    }

    private Span heading(String text) {
        Span span = new Span(text);
        span.getStyle().set("font-weight", "bold").set("font-size", "1.25em");
        return span;
    }

    private HorizontalLayout countryRow(Race race) {
        HorizontalLayout row = new HorizontalLayout();
        row.setAlignItems(FlexComponent.Alignment.CENTER);
        if (race.countryFlag() != null && !race.countryFlag().isEmpty()) {
            Image flag = new Image(race.countryFlag(), race.countryName());
            flag.setHeight("20px");
            row.add(flag);
        }
        row.add(new Span(race.location() + ", " + race.countryName()));
        return row;
    }

    private String format(OffsetDateTime dateTime) {
        return dateTime == null ? "—" : DATE_FORMAT.format(dateTime);
    }
}
```

- [ ] **Step 2: Compile and run the existing tests**

Run: `./gradlew test`
Expected: PASS — all Java tests compile and pass (no regressions).

- [ ] **Step 3: Manual verification — happy path**

Run: `./gradlew bootRun`, open `http://localhost:8080`.
1. Select **Spanish Grand Prix** (or whichever 2026 race has data). The Play button and Speed selector enable; the still SVG shows.
2. Press **Play**. The hand-traced SVG appears with a navy dot that moves around the circuit; motion is smooth (interpolated), not stepping.
3. Confirm the dot follows the **track line**. If it traces the right shape but is rotated/mirrored off the line, adjust `Track.CALIBRATION_BARCELONA` (`rotationQuarterTurns` 0–3, `flipX`, `flipY`) in `Track.java`, restart, and repeat until the dot sits on the line.
4. Let it run >1 minute of playback to confirm successive batches load seamlessly at each midpoint (no long pauses or jumps).
5. Press **Stop**: animation halts and the still SVG returns. Switch races: playback resets.

- [ ] **Step 4: Manual verification — no-data path**

Select a future race with no location data and press Play.
Expected: `Notification` "No tracking data available yet."; controls return to idle (button reads "▶ Play").

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/demo/MainView.java src/main/java/com/example/demo/Track.java
git commit -m "feat: add Play button and live driver tracking to MainView"
```

---

## Notes for the implementer

- **Why `meeting_key` not `country_name`:** three 2026 races are in the USA; `country_name=United States` returns multiple sessions. The `Race` record already carries `meetingKey`.
- **Why bounds are fetched upfront:** the data→SVG fit needs a stable data bounding box. Computing it from one streaming minute would make the fit shift mid-playback. ~2 minutes covers more than one lap at most circuits.
- **Client-driven cadence:** the next-batch request originates from a browser event (`requestNextBatch`), so the server can fetch and `pushBatch` within that same round-trip — no `@Push`/`UI.access` needed.
- **Extending to more drivers later:** `fetchLocations` already takes a `driverNumber`; batch JSON can grow a `driver` field and the element can hold a dot per driver. Only `#1` is wired now.
