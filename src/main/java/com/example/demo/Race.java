package com.example.demo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.OffsetDateTime;

/**
 * A single meeting (race weekend) from the OpenF1 {@code /meetings} endpoint.
 *
 * <p>JSON is snake_case; {@link JsonNaming} maps it onto these camelCase
 * components, and unknown fields are ignored so the API can add fields without
 * breaking parsing.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@JsonIgnoreProperties(ignoreUnknown = true)
public record Race(
        int meetingKey,
        String meetingName,
        String meetingOfficialName,
        String location,
        int countryKey,
        String countryCode,
        String countryName,
        String countryFlag,
        int circuitKey,
        String circuitShortName,
        String circuitType,
        String circuitInfoUrl,
        String circuitImage,
        String gmtOffset,
        OffsetDateTime dateStart,
        OffsetDateTime dateEnd,
        int year,
        boolean isCancelled) {

    /** True when this meeting is a Grand Prix (excludes testing etc.). */
    public boolean isGrandPrix() {
        return meetingName != null
                && meetingName.toLowerCase().contains("grand prix");
    }

    /**
     * Path to the local track SVG for this race's circuit, e.g.
     * {@code "tracks/melbourne-2.svg"}. Empty if no SVG is mapped.
     */
    public String trackSvgPath() {
        return Track.byCircuitKey(circuitKey)
                .map(track -> "tracks/" + track.getFileName())
                .orElse("");
    }
}
