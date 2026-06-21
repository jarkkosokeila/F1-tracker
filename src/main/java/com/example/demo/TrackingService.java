package com.example.demo;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Fetches race session metadata and driver location data from the OpenF1 API.
 */
@Service
public class TrackingService {

    private static final DateTimeFormatter API_DATE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss").withZone(ZoneOffset.UTC);

    private final RestClient restClient;

    // @Autowired marks this as the constructor Spring uses; without it Spring
    // cannot choose between this and the package-private test constructor below.
    @Autowired
    public TrackingService(@Value("${f1-api-url}") String apiBaseUrl) {
        this(RestClient.builder()
                .baseUrl(apiBaseUrl)
                .requestFactory(timeoutRequestFactory())
                .build());
    }

    private static SimpleClientHttpRequestFactory timeoutRequestFactory() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(java.time.Duration.ofSeconds(5));
        factory.setReadTimeout(java.time.Duration.ofSeconds(10));
        return factory;
    }

    TrackingService(RestClient restClient) {
        this.restClient = restClient;
    }

    /** Finds the Race session for a meeting, if one exists. */
    public Optional<Session> findRaceSession(int meetingKey) {
        Session[] sessions = restClient.get()
                .uri("sessions?meeting_key={mk}&session_name=Race", meetingKey)
                .retrieve()
                .body(Session[].class);

        if (sessions == null) {
            return Optional.empty();
        }
        return Arrays.stream(sessions).findFirst();
    }

    /**
     * Fetches one driver's location samples within a time window, sorted by date.
     * The OpenF1 {@code date>}/{@code date<} operators are sent percent-encoded.
     */
    public List<LocationSample> fetchLocations(long sessionKey, int driverNumber,
                                               Instant from, Instant to) {
        URI uri = URI.create("location?session_key=" + sessionKey
                + "&driver_number=" + driverNumber
                + "&date%3E" + API_DATE.format(from)
                + "&date%3C" + API_DATE.format(to));

        LocationSample[] samples = restClient.get()
                .uri(uri)
                .retrieve()
                .body(LocationSample[].class);

        if (samples == null) {
            return List.of();
        }
        return Arrays.stream(samples)
                .sorted(Comparator.comparing(LocationSample::date,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }
}
