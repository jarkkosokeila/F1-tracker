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
