package com.example.demo;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

/**
 * The F1 circuits with a local SVG drawing. Each constant maps the OpenF1
 * {@code circuit_key} to a human-friendly display name and the SVG file served
 * from {@code /tracks/<fileName>}.
 *
 * <p>{@code circuit_key} is used as the join key because the OpenF1
 * {@code circuit_short_name}/{@code location} values do not always match the SVG
 * filenames (e.g. Bahrain is "Sakhir", Monaco is "Monte Carlo").
 */
public enum Track {

    AUSTIN(9, "Austin", "austin-1.svg"),
    BAHRAIN(63, "Bahrain", "bahrain-1.svg"),
    BAKU(144, "Baku", "baku-1.svg"),
    BARCELONA(15, "Barcelona-Catalunya", "catalunya-6.svg"),
    HUNGARORING(4, "Hungaroring", "hungaroring-3.svg"),
    INTERLAGOS(14, "Interlagos", "interlagos-2.svg"),
    JEDDAH(149, "Jeddah", "jeddah-1.svg"),
    LAS_VEGAS(152, "Las Vegas", "las-vegas-1.svg"),
    LUSAIL(150, "Lusail", "lusail-1.svg"),
    MADRID(153, "Madrid", "madring-1.svg"),
    MARINA_BAY(61, "Marina Bay", "marina-bay-4.svg"),
    MELBOURNE(10, "Melbourne", "melbourne-2.svg"),
    MEXICO_CITY(65, "Mexico City", "mexico-city-3.svg"),
    MIAMI(151, "Miami", "miami-1.svg"),
    MONACO(22, "Monaco", "monaco-6.svg"),
    MONTREAL(23, "Montreal", "montreal-6.svg"),
    MONZA(39, "Monza", "monza-7.svg"),
    SHANGHAI(49, "Shanghai", "shanghai-1.svg"),
    SILVERSTONE(2, "Silverstone", "silverstone-8.svg"),
    SPA(7, "Spa-Francorchamps", "spa-francorchamps-4.svg"),
    SPIELBERG(19, "Spielberg", "spielberg-3.svg"),
    SUZUKA(46, "Suzuka", "suzuka-2.svg"),
    YAS_MARINA(70, "Yas Marina", "yas-marina-2.svg"),
    ZANDVOORT(55, "Zandvoort", "zandvoort-5.svg");

    private final int circuitKey;
    private final String displayName;
    private final String fileName;

    Track(int circuitKey, String displayName, String fileName) {
        this.circuitKey = circuitKey;
        this.displayName = displayName;
        this.fileName = fileName;
    }

    public int getCircuitKey() {
        return circuitKey;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getFileName() {
        return fileName;
    }

    /** Finds the track for an OpenF1 {@code circuit_key}, if one is mapped. */
    public static Optional<Track> byCircuitKey(int circuitKey) {
        return Arrays.stream(values())
                .filter(track -> track.circuitKey == circuitKey)
                .findFirst();
    }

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
}
