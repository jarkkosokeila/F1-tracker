package com.example.demo;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.Route;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * The main view: pick a 2026 F1 Grand Prix and see its circuit drawing and
 * details. Race data is fetched from the OpenF1 API when the view opens.
 */
@Route("")
public class MainView extends VerticalLayout {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");

    private final Image trackImage = new Image();
    private final VerticalLayout details = new VerticalLayout();
    private final HorizontalLayout raceDisplay = new HorizontalLayout();

    public MainView(RaceService raceService) {
        ComboBox<Race> raceSelect = new ComboBox<>("Race");
        raceSelect.setItemLabelGenerator(Race::meetingName);
        raceSelect.setPlaceholder("Select a race");
        raceSelect.setWidth("300px");

        try {
            List<Race> races = raceService.fetchGrandPrixRaces();
            raceSelect.setItems(races);
        } catch (RuntimeException e) {
            Notification.show("Could not load races from the F1 API: "
                    + e.getMessage());
        }

        trackImage.setMaxWidth("500px");
        details.setPadding(false);
        details.setSpacing(false);

        raceDisplay.setVisible(false);
        raceDisplay.setAlignItems(FlexComponent.Alignment.START);
        raceDisplay.add(trackImage, details);

        raceSelect.addValueChangeListener(event -> showRace(event.getValue()));

        add(raceSelect, raceDisplay);
    }

    private void showRace(Race race) {
        if (race == null) {
            raceDisplay.setVisible(false);
            return;
        }

        String svgPath = race.trackSvgPath();
        if (svgPath.isEmpty()) {
            trackImage.setVisible(false);
        } else {
            trackImage.setSrc(svgPath);
            trackImage.setAlt(race.meetingName());
            trackImage.setVisible(true);
        }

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

    private String format(java.time.OffsetDateTime dateTime) {
        return dateTime == null ? "—" : DATE_FORMAT.format(dateTime);
    }
}
