package com.example.demo;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.router.Route;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * The main view: pick a 2026 F1 Grand Prix, see its circuit and details, and
 * play back driver #1's live position around the track.
 */
@Route("")
public class MainView extends VerticalLayout {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final Duration BOUNDS_WINDOW = Duration.ofMinutes(2);
    private static final int DRIVER_NUMBER = 1;

    private final TrackingService trackingService;

    private final Image trackImage = new Image();
    private final VerticalLayout details = new VerticalLayout();
    private final HorizontalLayout raceDisplay = new HorizontalLayout();
    private final TrackMap trackMap = new TrackMap();
    private final Button playButton = new Button("▶ Play");
    private final Select<Integer> speedSelect = new Select<>();

    private Race currentRace;
    private boolean playing;

    // playback state
    private Session session;
    private Instant cursor;

    public MainView(RaceService raceService, TrackingService trackingService) {
        this.trackingService = trackingService;

        ComboBox<Race> raceSelect = new ComboBox<>("Race");
        raceSelect.setItemLabelGenerator(Race::meetingName);
        raceSelect.setPlaceholder("Select a race");
        raceSelect.setWidth("300px");

        try {
            raceSelect.setItems(raceService.fetchGrandPrixRaces());
        } catch (RuntimeException e) {
            Notification.show("Could not load races from the F1 API: " + e.getMessage());
        }

        speedSelect.setLabel("Speed");
        speedSelect.setItems(1, 4, 10);
        speedSelect.setValue(4);
        speedSelect.setItemLabelGenerator(s -> s + "×");
        speedSelect.setWidth("100px");

        playButton.addClickListener(e -> togglePlay());
        setControlsEnabled(false);

        trackMap.setNextBatchHandler(this::streamNextBatch);

        trackImage.setMaxWidth("500px");
        trackMap.getElement().getStyle().set("width", "500px").set("max-width", "500px");
        trackMap.setVisible(false);
        details.setPadding(false);
        details.setSpacing(false);

        raceDisplay.setVisible(false);
        raceDisplay.setAlignItems(FlexComponent.Alignment.START);
        raceDisplay.add(trackImage, trackMap, details);

        raceSelect.addValueChangeListener(event -> showRace(event.getValue()));

        HorizontalLayout controls = new HorizontalLayout(raceSelect, speedSelect, playButton);
        controls.setAlignItems(FlexComponent.Alignment.BASELINE);

        add(controls, raceDisplay);
    }

    private void showRace(Race race) {
        stopPlayback();
        this.currentRace = race;

        if (race == null) {
            raceDisplay.setVisible(false);
            setControlsEnabled(false);
            return;
        }

        String svgPath = race.trackSvgPath();
        boolean hasTrack = !svgPath.isEmpty();
        trackImage.setVisible(hasTrack);
        if (hasTrack) {
            trackImage.setSrc(svgPath);
            trackImage.setAlt(race.meetingName());
        }
        setControlsEnabled(hasTrack);

        details.removeAll();
        details.add(heading(race.meetingName()));
        if (race.meetingOfficialName() != null) {
            details.add(new Span(race.meetingOfficialName()));
        }
        details.add(countryRow(race));
        details.add(new Span("Start: " + format(race.dateStart())));
        details.add(new Span("End: " + format(race.dateEnd())));

        raceDisplay.setVisible(true);
    }

    private void togglePlay() {
        if (playing) {
            stopPlayback();
        } else {
            startPlayback();
        }
    }

    private void startPlayback() {
        if (currentRace == null) {
            return;
        }
        Optional<Session> found = trackingService.findRaceSession(currentRace.meetingKey());
        if (found.isEmpty()) {
            Notification.show("No tracking data available yet.");
            return;
        }
        this.session = found.get();
        Instant start = session.dateStart().toInstant();

        // Upfront bounds calibration from the first couple of minutes.
        List<LocationSample> boundsSamples = trackingService.fetchLocations(
                session.sessionKey(), DRIVER_NUMBER, start, start.plus(BOUNDS_WINDOW));
        Optional<LocationData.BoundingBox> bounds = LocationData.boundingBox(boundsSamples);
        if (bounds.isEmpty()) {
            Notification.show("No tracking data available yet.");
            return;
        }
        LocationData.BoundingBox b = bounds.get();

        Track.Calibration calibration = Track.byCircuitKey(currentRace.circuitKey())
                .map(Track::getCalibration)
                .orElse(Track.Calibration.IDENTITY);

        trackImage.setVisible(false);
        trackMap.setVisible(true);
        trackMap.loadTrack(currentRace.trackSvgPath(), calibration);
        trackMap.setDataBounds(b.minX(), b.minY(), b.maxX(), b.maxY());

        this.cursor = start;
        this.playing = true;
        playButton.setText("■ Stop");

        streamNextBatch();                 // push the first 1-minute window
        trackMap.startPlayback(speedSelect.getValue());
    }

    /** Fetches and pushes the next race-time window, or stops at session end. */
    private void streamNextBatch() {
        if (!playing || session == null) {
            return;
        }
        Instant end = session.dateEnd().toInstant();
        Optional<LocationData.TimeWindow> window =
                LocationData.nextWindow(cursor, end, WINDOW);
        if (window.isEmpty()) {
            trackMap.stop();
            return;
        }
        LocationData.TimeWindow w = window.get();
        List<LocationSample> samples = trackingService.fetchLocations(
                session.sessionKey(), DRIVER_NUMBER, w.from(), w.to());
        cursor = w.to();
        trackMap.pushBatch(LocationData.toBatchJson(samples, session.dateStart(), w.to()));
    }

    private void stopPlayback() {
        if (playing) {
            trackMap.stop();
        }
        playing = false;
        session = null;
        cursor = null;
        trackMap.setVisible(false);
        trackImage.setVisible(currentRace != null && !currentRace.trackSvgPath().isEmpty());
        playButton.setText("▶ Play");
    }

    private void setControlsEnabled(boolean enabled) {
        playButton.setEnabled(enabled);
        speedSelect.setEnabled(enabled);
    }

    private Span heading(String text) {
        Span span = new Span(text);
        span.getStyle().set("font-weight", "bold").set("font-size", "1.25em");
        return span;
    }

    private HorizontalLayout countryRow(Race race) {
        HorizontalLayout row = new HorizontalLayout();
        row.setAlignItems(FlexComponent.Alignment.CENTER);
        if (race.countryFlag() != null && !race.countryFlag().isEmpty()) {
            Image flag = new Image(race.countryFlag(), race.countryName());
            flag.setHeight("20px");
            row.add(flag);
        }
        row.add(new Span(race.location() + ", " + race.countryName()));
        return row;
    }

    private String format(OffsetDateTime dateTime) {
        return dateTime == null ? "—" : DATE_FORMAT.format(dateTime);
    }
}
