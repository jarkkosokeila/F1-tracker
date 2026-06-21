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
     * Serializes samples to {@code {"until":<ms>,"points":[{"x":..,"y":..,"t":ms}]}}
     * where {@code t} and {@code until} are milliseconds since {@code sessionStart}
     * (race-time clock); {@code until} is the end of this batch's window so the
     * client can pace the next request even when there are no points.
     */
    public static String toBatchJson(List<LocationSample> samples,
                                     OffsetDateTime sessionStart, Instant windowEnd) {
        long until = Duration.between(sessionStart.toInstant(), windowEnd).toMillis();
        StringJoiner points = new StringJoiner(",", "[", "]");
        for (LocationSample s : samples) {
            long t = Duration.between(sessionStart.toInstant(), s.date().toInstant())
                    .toMillis();
            points.add("{\"x\":" + s.x() + ",\"y\":" + s.y() + ",\"t\":" + t + "}");
        }
        return "{\"until\":" + until + ",\"points\":" + points + "}";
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
