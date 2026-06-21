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
