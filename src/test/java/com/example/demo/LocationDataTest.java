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
    void toBatchJsonUsesMillisSinceSessionStartAndIncludesWindowEnd() {
        OffsetDateTime start = OffsetDateTime.parse("2026-06-14T13:00:00+00:00");
        Instant windowEnd = Instant.parse("2026-06-14T13:01:00Z");
        List<LocationSample> samples = List.of(
                sample(1.5, 2.5, "2026-06-14T13:00:00+00:00"),
                sample(3.0, 4.0, "2026-06-14T13:00:00.250+00:00"));

        String json = LocationData.toBatchJson(samples, start, windowEnd);

        assertEquals(
                "{\"until\":60000,\"points\":[{\"x\":1.5,\"y\":2.5,\"t\":0},"
                        + "{\"x\":3.0,\"y\":4.0,\"t\":250}]}",
                json);
    }

    @Test
    void toBatchJsonWithNoSamplesStillReportsWindowEnd() {
        OffsetDateTime start = OffsetDateTime.parse("2026-06-14T13:00:00+00:00");
        Instant windowEnd = Instant.parse("2026-06-14T13:01:00Z");

        assertEquals("{\"until\":60000,\"points\":[]}",
                LocationData.toBatchJson(List.of(), start, windowEnd));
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
