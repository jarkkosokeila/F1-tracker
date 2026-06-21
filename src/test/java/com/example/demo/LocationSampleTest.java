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
