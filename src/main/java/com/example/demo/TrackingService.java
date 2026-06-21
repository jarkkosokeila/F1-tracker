package com.example.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.Optional;

/**
 * Fetches race session metadata and driver location data from the OpenF1 API.
 */
@Service
public class TrackingService {

    private final RestClient restClient;

    public TrackingService(@Value("${f1-api-url}") String apiBaseUrl) {
        this(RestClient.create(apiBaseUrl));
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
}
