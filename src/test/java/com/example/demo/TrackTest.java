package com.example.demo;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrackTest {

    private static final Path TRACKS_DIR =
            Paths.get("src/main/resources/META-INF/resources/tracks");

    @Test
    void everyTrackPointsToAnExistingSvgFile() {
        for (Track track : Track.values()) {
            Path svg = TRACKS_DIR.resolve(track.getFileName());
            assertTrue(Files.exists(svg),
                    () -> "Missing SVG for " + track + ": " + svg);
        }
    }

    @Test
    void barcelonaHasNonIdentityCalibration() {
        assertEquals(Track.BARCELONA.getCalibration(),
                Track.CALIBRATION_BARCELONA);
    }

    @Test
    void uncalibratedTrackUsesIdentity() {
        assertEquals(Track.Calibration.IDENTITY, Track.MONZA.getCalibration());
    }
}
