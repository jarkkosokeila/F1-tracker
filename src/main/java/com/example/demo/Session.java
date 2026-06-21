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
