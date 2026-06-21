package com.example.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Fetches the F1 race calendar from the OpenF1 REST API.
 */
@Service
public class RaceService {

    private final RestClient restClient;

    public RaceService(@Value("${f1-api-url}") String apiBaseUrl) {
        this.restClient = RestClient.create(apiBaseUrl);
    }

    /**
     * Fetches the 2026 meetings, keeps only Grand Prix events, and sorts them by
     * start date.
     *
     * @throws org.springframework.web.client.RestClientException on HTTP or
     *         parse failure
     */
    public List<Race> fetchGrandPrixRaces() {
        Race[] races = restClient.get()
                .uri("meetings?year=2026")
                .retrieve()
                .body(Race[].class);

        if (races == null) {
            return List.of();
        }

        return Arrays.stream(races)
                .filter(Race::isGrandPrix)
                .sorted(Comparator.comparing(Race::dateStart,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }
}
