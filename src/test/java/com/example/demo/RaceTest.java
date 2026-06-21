package com.example.demo;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaceTest {

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    private static final String SAMPLE_JSON = """
            {
                "meeting_key": 1279,
                "meeting_name": "Australian Grand Prix",
                "meeting_official_name": "FORMULA 1 QATAR AIRWAYS AUSTRALIAN GRAND PRIX 2026",
                "location": "Melbourne",
                "country_key": 5,
                "country_code": "AUS",
                "country_name": "Australia",
                "country_flag": "https://example.com/australia-flag.png",
                "circuit_key": 10,
                "circuit_short_name": "Melbourne",
                "circuit_type": "Temporary - Street",
                "circuit_info_url": "https://api.multiviewer.app/api/v1/circuits/10/2026",
                "circuit_image": "https://example.com/australia.png",
                "gmt_offset": "11:00:00",
                "date_start": "2026-03-06T01:30:00+00:00",
                "date_end": "2026-03-08T06:00:00+00:00",
                "year": 2026,
                "is_cancelled": false
            }
            """;

    @Test
    void parsesAllSampleFields() throws Exception {
        Race race = objectMapper.readValue(SAMPLE_JSON, Race.class);

        assertEquals(1279, race.meetingKey());
        assertEquals("Australian Grand Prix", race.meetingName());
        assertEquals("FORMULA 1 QATAR AIRWAYS AUSTRALIAN GRAND PRIX 2026",
                race.meetingOfficialName());
        assertEquals("Melbourne", race.location());
        assertEquals("AUS", race.countryCode());
        assertEquals("Australia", race.countryName());
        assertEquals(10, race.circuitKey());
        assertEquals("Temporary - Street", race.circuitType());
        assertEquals("11:00:00", race.gmtOffset());
        assertEquals(OffsetDateTime.parse("2026-03-06T01:30:00+00:00"),
                race.dateStart());
        assertEquals(2026, race.year());
        assertFalse(race.isCancelled());
    }

    @Test
    void resolvesTrackSvgPathFromCircuitKey() throws Exception {
        Race race = objectMapper.readValue(SAMPLE_JSON, Race.class);

        assertEquals("tracks/melbourne-2.svg", race.trackSvgPath());
    }

    @Test
    void isGrandPrixIsCaseInsensitiveAndExcludesTesting() throws Exception {
        Race grandPrix = objectMapper.readValue(SAMPLE_JSON, Race.class);
        assertTrue(grandPrix.isGrandPrix());

        String testingJson = SAMPLE_JSON.replace(
                "\"Australian Grand Prix\"", "\"Pre-Season Testing\"");
        Race testing = objectMapper.readValue(testingJson, Race.class);
        assertFalse(testing.isGrandPrix());
    }
}
